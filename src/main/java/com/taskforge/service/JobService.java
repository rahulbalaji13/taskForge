package com.taskforge.service;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.taskforge.dto.JobResponse;
import com.taskforge.dto.JobSummaryResponse;
import com.taskforge.dto.MetricsSummaryResponse;
import com.taskforge.dto.SubmitJobRequest;
import com.taskforge.entity.Job;
import com.taskforge.entity.OutboxEvent;
import com.taskforge.enums.JobStatus;
import com.taskforge.enums.JobType;
import com.taskforge.exception.ResourceNotFoundException;
import com.taskforge.repository.JobRepository;
import com.taskforge.repository.OutboxEventRepository;
import com.taskforge.repository.WorkerNodeRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class JobService {
	private static final TypeReference<Map<String, Object>> PAYLOAD_TYPE = new TypeReference<>() {};
	private final JobRepository jobs;
	private final OutboxEventRepository outbox;
	private final WorkerNodeRepository workers;
	private final IdempotencyCache idempotencyCache;
	private final ObjectMapper objectMapper;
	private final TransactionTemplate transactions;
	private final int workerStaleAfterSeconds;
	private final boolean rabbitEnabled;

	public JobService(JobRepository jobs, OutboxEventRepository outbox, WorkerNodeRepository workers,
			IdempotencyCache idempotencyCache, ObjectMapper objectMapper,
			PlatformTransactionManager transactionManager,
			@Value("${taskforge.worker.stale-after-seconds:30}") int workerStaleAfterSeconds,
			@Value("${taskforge.messaging.rabbit.enabled:false}") boolean rabbitEnabled) {
		this.jobs = jobs;
		this.outbox = outbox;
		this.workers = workers;
		this.idempotencyCache = idempotencyCache;
		this.objectMapper = objectMapper;
		this.transactions = new TransactionTemplate(transactionManager);
		this.workerStaleAfterSeconds = workerStaleAfterSeconds;
		this.rabbitEnabled = rabbitEnabled;
	}

	public JobResponse submit(SubmitJobRequest request, String headerKey) {
		String key = headerKey == null || headerKey.isBlank() ? request.idempotencyKey() : headerKey;
		if (key != null && !key.isBlank()) {
			Job cached = idempotencyCache.get(key).flatMap(jobs::findById).orElse(null);
			if (cached != null) return toResponse(cached);
			Job existing = jobs.findByIdempotencyKey(key).orElse(null);
			if (existing != null) {
				idempotencyCache.put(key, existing.getId());
				return toResponse(existing);
			}
		} else {
			key = null;
		}
		final String idempotencyKey = key;
		try {
			Job created = transactions.execute(status -> {
				Instant now = Instant.now();
				Job job = new Job();
				job.setId(UUID.randomUUID());
				job.setIdempotencyKey(idempotencyKey);
				job.setJobType(request.jobType());
				job.setPayload(serialize(request.payload()));
				job.setPriority(request.effectivePriority());
				job.setAttempts(0);
				job.setMaxAttempts(request.effectiveMaxAttempts());
				job.setScheduledAt(request.scheduledAt());
				job.setNextRunAt(request.scheduledAt() == null ? now : request.scheduledAt());
				job.setCreatedAt(now);
				job.setStatus(request.scheduledAt() != null && request.scheduledAt().isAfter(now)
						? JobStatus.SCHEDULED : JobStatus.PENDING);
				jobs.saveAndFlush(job);
				if (rabbitEnabled) {
					outbox.save(new OutboxEvent(job.getId(), "JOB_DISPATCH", job.getId().toString(), now));
				}
				return job;
			});
			JobResponse response = toResponse(created);
			if (idempotencyKey != null) idempotencyCache.put(idempotencyKey, created.getId());
			return response;
		} catch (DataIntegrityViolationException exception) {
			if (idempotencyKey != null) {
				Job existing = jobs.findByIdempotencyKey(idempotencyKey).orElseThrow(() -> exception);
				idempotencyCache.put(idempotencyKey, existing.getId());
				return toResponse(existing);
			}
			throw exception;
		}
	}

	public JobResponse get(UUID id) { return toResponse(findJob(id)); }

	public Page<JobSummaryResponse> list(JobStatus status, JobType jobType, Integer minPriority, Pageable pageable) {
		Specification<Job> spec = (root, query, cb) -> cb.conjunction();
		if (status != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
		if (jobType != null) spec = spec.and((root, query, cb) -> cb.equal(root.get("jobType"), jobType));
		if (minPriority != null) spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("priority"), minPriority));
		return jobs.findAll(spec, pageable).map(job -> new JobSummaryResponse(job.getId(), job.getJobType(),
				job.getPriority(), job.getStatus(), job.getAttempts(), job.getMaxAttempts(),
				job.getCreatedAt(), job.getLastError()));
	}

	public JobResponse cancel(UUID id) {
		return transactions.execute(status -> {
			Job job = findJob(id);
			if (job.getStatus() != JobStatus.PENDING && job.getStatus() != JobStatus.SCHEDULED
					&& job.getStatus() != JobStatus.RETRYING && job.getStatus() != JobStatus.QUEUED) {
				throw new IllegalStateException("Only pending, scheduled, queued, or retrying jobs can be cancelled");
			}
			job.setStatus(JobStatus.CANCELLED);
			job.setCompletedAt(Instant.now());
			return toResponse(jobs.save(job));
		});
	}

	public JobResponse replay(UUID id) {
		return transactions.execute(status -> {
			Job job = findJob(id);
			if (job.getStatus() != JobStatus.DEAD_LETTER && job.getStatus() != JobStatus.FAILED) {
				throw new IllegalStateException("Only failed or dead-letter jobs can be replayed");
			}
			job.setStatus(JobStatus.PENDING);
			job.setAttempts(0);
			job.setLastError(null);
			job.setStartedAt(null);
			job.setCompletedAt(null);
			job.setNextRunAt(Instant.now());
			job.setLockedAt(null);
			job.setLockedBy(null);
			Job replayed = jobs.save(job);
			Instant now = Instant.now();
			if (rabbitEnabled) {
				outbox.save(new OutboxEvent(replayed.getId(), "JOB_DISPATCH", replayed.getId().toString(), now));
			}
			return toResponse(replayed);
		});
	}

	public MetricsSummaryResponse metrics() {
		Map<JobStatus, Long> counts = new EnumMap<>(JobStatus.class);
		for (JobStatus status : JobStatus.values()) counts.put(status, jobs.countByStatus(status));
		double averageLatency = jobs.findByStatusOrderByCompletedAtDesc(JobStatus.COMPLETED, PageRequest.of(0, 100))
				.stream().filter(job -> job.getStartedAt() != null && job.getCompletedAt() != null)
				.mapToLong(job -> Duration.between(job.getStartedAt(), job.getCompletedAt()).toMillis())
				.average().orElse(0);
		long finished = counts.get(JobStatus.COMPLETED) + counts.get(JobStatus.FAILED)
				+ counts.get(JobStatus.DEAD_LETTER);
		double failureRate = finished == 0 ? 0 : (double) (counts.get(JobStatus.FAILED)
				+ counts.get(JobStatus.DEAD_LETTER)) / finished;
		long activeWorkers = workers.countByStatusAndLastHeartbeatAtAfter(
				com.taskforge.entity.WorkerNode.Status.ACTIVE, Instant.now().minusSeconds(workerStaleAfterSeconds));
		return new MetricsSummaryResponse(jobs.count(), Map.copyOf(counts),
				activeWorkers, averageLatency, failureRate);
	}

	private Job findJob(UUID id) {
		return jobs.findById(id).orElseThrow(() -> new ResourceNotFoundException("Job " + id + " was not found"));
	}

	private JobResponse toResponse(Job job) {
		try {
			return new JobResponse(job.getId(), job.getJobType(),
					objectMapper.readValue(job.getPayload(), PAYLOAD_TYPE), job.getPriority(), job.getStatus(),
					job.getAttempts(), job.getMaxAttempts(), job.getScheduledAt(), job.getNextRunAt(),
					job.getCreatedAt(), job.getStartedAt(), job.getCompletedAt(), job.getLastError());
		} catch (JacksonException exception) {
			throw new IllegalStateException("Stored job payload is invalid JSON", exception);
		}
	}

	private String serialize(Map<String, Object> payload) {
		try {
			return objectMapper.writeValueAsString(payload);
		} catch (JacksonException exception) {
			throw new IllegalArgumentException("Job payload could not be serialized", exception);
		}
	}
}
