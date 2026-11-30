package com.taskforge.worker;

import com.taskforge.entity.Job;
import com.taskforge.entity.WorkerNode;
import com.taskforge.repository.WorkerNodeRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.net.InetAddress;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class WorkerEngine {
	private static final Logger log = LoggerFactory.getLogger(WorkerEngine.class);
	private final JobExecutionService execution;
	private final WorkerNodeRepository workers;
	private final Executor executor;
	private final Map<com.taskforge.enums.JobType, JobHandler> handlers;
	private final String workerId = UUID.randomUUID().toString();
	private final AtomicInteger inFlight = new AtomicInteger();
	private final int poolSize;

	public WorkerEngine(JobExecutionService execution, WorkerNodeRepository workers,
			@Qualifier("jobWorkerExecutor") Executor executor, List<JobHandler> handlers,
			@Value("${taskforge.worker.pool-size:4}") int poolSize) {
		this.execution = execution;
		this.workers = workers;
		this.executor = executor;
		this.handlers = handlers.stream().collect(Collectors.toUnmodifiableMap(JobHandler::supports, Function.identity()));
		this.poolSize = poolSize;
	}

	@PostConstruct
	void register() {
		try {
			String host = InetAddress.getLocalHost().getHostName();
			WorkerNode node = new WorkerNode(workerId, host, Instant.now());
			workers.save(node);
			log.info("Registered TaskForge worker {} on {}", workerId, host);
		} catch (java.net.UnknownHostException exception) {
			throw new IllegalStateException("Unable to determine worker host name", exception);
		}
	}

	@Scheduled(fixedDelayString = "${taskforge.worker.poll-interval-ms:250}")
	public void dispatch() {
		int capacity = poolSize - inFlight.get();
		if (capacity <= 0) return;
		for (UUID id : execution.candidates(capacity)) {
			Job job = execution.claim(id, workerId);
			if (job == null) continue;
			inFlight.incrementAndGet();
			try {
				executor.execute(() -> run(job));
			} catch (RuntimeException exception) {
				inFlight.decrementAndGet();
				execution.fail(job.getId(), workerId, job.getAttempts(), job.getMaxAttempts(), exception);
				log.error("Unable to schedule job {} for execution", job.getId(), exception);
			}
		}
	}

	@Scheduled(fixedDelayString = "${taskforge.worker.heartbeat-interval-ms:5000}")
	@Transactional
	public void heartbeat() {
		WorkerNode node = workers.findById(workerId).orElseThrow(
				() -> new IllegalStateException("Registered worker node disappeared: " + workerId));
		node.setLastHeartbeatAt(Instant.now());
		workers.save(node);
	}

	@PreDestroy
	@Transactional
	void stop() {
		workers.findById(workerId).ifPresent(node -> {
			node.setStatus(WorkerNode.Status.STOPPED);
			node.setLastHeartbeatAt(Instant.now());
			workers.save(node);
		});
	}

	private void run(Job job) {
		try {
			JobHandler handler = handlers.get(job.getJobType());
			if (handler == null) throw new IllegalStateException("No handler registered for " + job.getJobType());
			handler.execute(execution.context(job));
			execution.complete(job.getId(), workerId);
		} catch (Exception exception) {
			log.warn("Job {} attempt {} failed", job.getId(), job.getAttempts(), exception);
			execution.fail(job.getId(), workerId, job.getAttempts(), job.getMaxAttempts(), exception);
		} finally {
			inFlight.decrementAndGet();
		}
	}
}
