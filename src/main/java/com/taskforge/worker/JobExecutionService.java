package com.taskforge.worker;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.taskforge.entity.Job;
import com.taskforge.entity.OutboxEvent;
import com.taskforge.enums.JobStatus;
import com.taskforge.repository.JobRepository;
import com.taskforge.repository.OutboxEventRepository;
import com.taskforge.util.RetryPolicy;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobExecutionService {
	private static final Logger log = LoggerFactory.getLogger(JobExecutionService.class);
	private static final List<JobStatus> ELIGIBLE = List.of(JobStatus.PENDING, JobStatus.SCHEDULED, JobStatus.RETRYING);
	private static final TypeReference<Map<String, Object>> PAYLOAD_TYPE = new TypeReference<>() {};
	private final JobRepository jobs;
	private final OutboxEventRepository outbox;
	private final ObjectMapper objectMapper;
	private final RetryPolicy retryPolicy;
	private final boolean rabbitEnabled;

	public JobExecutionService(JobRepository jobs, OutboxEventRepository outbox, ObjectMapper objectMapper,
			RetryPolicy retryPolicy,
			@Value("${taskforge.messaging.rabbit.enabled:false}") boolean rabbitEnabled) {
		this.jobs = jobs;
		this.outbox = outbox;
		this.objectMapper = objectMapper;
		this.retryPolicy = retryPolicy;
		this.rabbitEnabled = rabbitEnabled;
	}

	public List<UUID> candidates(int limit) {
		return jobs.findByStatusInAndNextRunAtLessThanEqualOrderByPriorityDescCreatedAtAsc(
				ELIGIBLE, Instant.now(), PageRequest.of(0, limit)).stream().map(Job::getId).toList();
	}

	public List<Job> staleJobs(Instant cutoff) {
		return jobs.findByStatusAndLockedAtBefore(JobStatus.RUNNING, cutoff);
	}

	@Transactional
	public Job claim(UUID id, String workerId) {
		Instant now = Instant.now();
		if (jobs.claim(id, JobStatus.RUNNING, workerId, now, ELIGIBLE) != 1) return null;
		return jobs.findById(id).orElseThrow(() -> new IllegalStateException("Claimed job disappeared: " + id));
	}

	@Transactional
	public void complete(UUID id, String workerId) {
		if (jobs.finish(id, JobStatus.RUNNING, workerId, JobStatus.COMPLETED, Instant.now(),
				null, Instant.now()) != 1) {
			log.warn("Worker {} could not complete job {}; its claim is no longer active", workerId, id);
		}
	}

	@Transactional
	public void fail(UUID id, String workerId, int attempts, int maxAttempts, Exception failure) {
		Instant now = Instant.now();
		boolean deadLetter = attempts >= maxAttempts;
		Instant retryAt = deadLetter ? now : now.plusMillis(retryPolicy.delayFor(attempts));
		JobStatus target = deadLetter ? JobStatus.DEAD_LETTER : JobStatus.RETRYING;
		String error = failure.getClass().getSimpleName() + ": " + String.valueOf(failure.getMessage());
		if (jobs.finish(id, JobStatus.RUNNING, workerId, target, retryAt, error,
				deadLetter ? now : null) == 1 && deadLetter && rabbitEnabled) {
			outbox.save(new OutboxEvent(id, "JOB_DEAD_LETTER", id.toString(), now));
		}
	}

	@Transactional
	public void recoverStale(UUID id, String workerId, Instant lockedBefore, boolean exhausted) {
		Instant now = Instant.now();
		JobStatus target = exhausted ? JobStatus.DEAD_LETTER : JobStatus.RETRYING;
		String error = "Worker heartbeat expired while job was running";
		if (jobs.recover(id, JobStatus.RUNNING, workerId, lockedBefore, target, now,
				error, exhausted ? now : null) == 1 && exhausted && rabbitEnabled) {
			outbox.save(new OutboxEvent(id, "JOB_DEAD_LETTER", id.toString(), now));
		}
	}

	public JobExecutionContext context(Job job) {
		try {
			Map<String, Object> payload = objectMapper.readValue(job.getPayload(), PAYLOAD_TYPE);
			return new JobExecutionContext(job.getId(), job.getAttempts(), payload);
		} catch (JacksonException exception) {
			throw new IllegalStateException("Stored payload is invalid JSON for job " + job.getId(), exception);
		}
	}

}
