package com.taskforge.service;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import com.taskforge.entity.OutboxEvent;
import com.taskforge.enums.JobStatus;
import com.taskforge.repository.JobRepository;
import com.taskforge.repository.OutboxEventRepository;
import com.taskforge.worker.JobExecutionService;
import com.taskforge.util.RetryPolicy;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class JobExecutionServiceTest {
	@Mock JobRepository jobs;
	@Mock OutboxEventRepository outbox;
	private JobExecutionService service;

	@BeforeEach
	void setUp() {
		service = new JobExecutionService(jobs, outbox, new ObjectMapper(), new RetryPolicy(100, 0), true);
	}

	@Test
	void retriesWithExponentialBackoffAndJitterBound() {
		when(jobs.finish(any(), eq(JobStatus.RUNNING), any(), eq(JobStatus.RETRYING),
				any(), any(), any())).thenReturn(1);
		long before = System.currentTimeMillis();

		service.fail(UUID.randomUUID(), "worker", 1, 3, new IllegalStateException("temporary"));

		ArgumentCaptor<Instant> retryAt = ArgumentCaptor.forClass(Instant.class);
		verify(jobs).finish(any(), eq(JobStatus.RUNNING), eq("worker"), eq(JobStatus.RETRYING),
				retryAt.capture(), eq("IllegalStateException: temporary"), isNull());
		long delay = retryAt.getValue().toEpochMilli() - before;
		assertTrue(delay >= 200 && delay < 1500, "attempt one should use the 2x base delay plus bounded jitter");
		verify(outbox, never()).save(any(OutboxEvent.class));
	}

	@Test
	void sendsExhaustedFailureToDeadLetterOutbox() {
		UUID jobId = UUID.randomUUID();
		when(jobs.finish(any(), eq(JobStatus.RUNNING), any(), eq(JobStatus.DEAD_LETTER),
				any(), any(), any())).thenReturn(1);

		service.fail(jobId, "worker", 2, 2, new IllegalStateException("permanent"));

		verify(jobs).finish(eq(jobId), eq(JobStatus.RUNNING), eq("worker"), eq(JobStatus.DEAD_LETTER),
				any(), eq("IllegalStateException: permanent"), any());
		verify(outbox).save(any(OutboxEvent.class));
	}
}
