package com.taskforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.taskforge.dto.JobResponse;
import com.taskforge.repository.OutboxEventRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"taskforge.worker.poll-interval-ms=50",
		"taskforge.worker.heartbeat-interval-ms=1000",
		"taskforge.retry.base-delay-ms=100",
		"taskforge.retry.max-jitter-ms=0",
		"taskforge.handlers.failing-job-failures=2"
})
class TaskForgeIntegrationTests {
	@LocalServerPort int port;
	@Autowired ObjectMapper objectMapper;
	@Autowired OutboxEventRepository outbox;
	private final HttpClient client = HttpClient.newHttpClient();

	@Test
	void lifecycleIdempotencyCancellationRetriesAndConcurrentSubmission() throws Exception {
		HttpResponse<String> health = get("/actuator/health");
		assertEquals(200, health.statusCode());
		assertTrue(health.body().contains("\"status\":\"UP\""));
		HttpResponse<String> dashboard = get("/");
		assertEquals(200, dashboard.statusCode());
		assertTrue(dashboard.body().contains("TaskForge"));

		String uniqueKey = "report-" + java.util.UUID.randomUUID();
		Map<String, Object> report = request("REPORT_GENERATION", 3);
		JobResponse first = postJob(report, uniqueKey);
		JobResponse duplicate = postJob(report, uniqueKey);
		assertEquals(first.id(), duplicate.id());
		JobResponse completed = awaitStatus(first.id(), "COMPLETED", 8);
		assertEquals("COMPLETED", completed.status().name());
		assertEquals(1, outbox.countByAggregateId(first.id()));

		String concurrentKey = "parallel-" + java.util.UUID.randomUUID();
		var executor = Executors.newFixedThreadPool(16);
		try {
			List<CompletableFuture<JobResponse>> submissions = new ArrayList<>();
			for (int i = 0; i < 24; i++) {
				submissions.add(CompletableFuture.supplyAsync(() -> {
					try {
						return postJob(report, concurrentKey);
					} catch (Exception exception) {
						throw new RuntimeException(exception);
					}
				}, executor));
			}
			List<JobResponse> results = submissions.stream().map(CompletableFuture::join).toList();
			assertTrue(results.stream().allMatch(job -> job.id().equals(results.getFirst().id())));
			assertEquals(1, outbox.countByAggregateId(results.getFirst().id()));
		} finally {
			executor.shutdownNow();
		}

		JobResponse scheduled = postJob(Map.of("jobType", "REPORT_GENERATION", "payload", Map.of(),
				"scheduledAt", Instant.now().plusSeconds(3600).toString()), null);
		JobResponse cancelled = post("/api/v1/jobs/" + scheduled.id() + "/cancel", "");
		assertEquals("CANCELLED", cancelled.status().name());

		JobResponse failing = postJob(request("FAILING_TEST_JOB", 2), null);
		JobResponse deadLetter = awaitStatus(failing.id(), "DEAD_LETTER", 10);
		assertEquals(2, deadLetter.attempts());
		assertNotNull(deadLetter.lastError());
		JobResponse replayed = post("/api/v1/jobs/" + failing.id() + "/replay", "");
		assertEquals(failing.id(), replayed.id());
		assertEquals("PENDING", replayed.status().name());
	}

	private Map<String, Object> request(String type, int maxAttempts) {
		return Map.of("jobType", type, "payload", Map.of("test", true), "maxAttempts", maxAttempts);
	}

	private JobResponse postJob(Map<String, Object> body, String idempotencyKey) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(uri("/api/v1/jobs"))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
		if (idempotencyKey != null) request.header("Idempotency-Key", idempotencyKey);
		HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
		assertEquals(201, response.statusCode(), response.body());
		return objectMapper.readValue(response.body(), JobResponse.class);
	}

	private JobResponse post(String path, String body) throws Exception {
		HttpResponse<String> response = client.send(HttpRequest.newBuilder(uri(path))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
		assertTrue(response.statusCode() >= 200 && response.statusCode() < 300, response.body());
		return objectMapper.readValue(response.body(), JobResponse.class);
	}

	private JobResponse awaitStatus(java.util.UUID id, String expected, int seconds) throws Exception {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
		JobResponse latest;
		do {
			HttpResponse<String> response = get("/api/v1/jobs/" + id);
			latest = objectMapper.readValue(response.body(), JobResponse.class);
			if (latest.status().name().equals(expected)) return latest;
			Thread.sleep(50);
		} while (System.nanoTime() < deadline);
		throw new AssertionError("Job " + id + " did not reach " + expected + "; was " + latest.status());
	}

	private HttpResponse<String> get(String path) throws Exception {
		return client.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
	}

	private URI uri(String path) { return URI.create("http://localhost:" + port + path); }
}
