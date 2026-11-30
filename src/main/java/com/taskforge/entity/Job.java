package com.taskforge.entity;

import com.taskforge.enums.JobStatus;
import com.taskforge.enums.JobType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "jobs")
public class Job {
	@Id
	private UUID id;

	@Column(name = "idempotency_key", unique = true)
	private String idempotencyKey;

	@Enumerated(EnumType.STRING)
	@Column(name = "job_type", nullable = false)
	private JobType jobType;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String payload;

	@Column(nullable = false)
	private int priority;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private JobStatus status;

	@Column(nullable = false)
	private int attempts;

	@Column(name = "max_attempts", nullable = false)
	private int maxAttempts;

	@Column(name = "scheduled_at")
	private Instant scheduledAt;

	@Column(name = "next_run_at", nullable = false)
	private Instant nextRunAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "started_at")
	private Instant startedAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	@Column(name = "locked_by")
	private String lockedBy;

	@Column(name = "locked_at")
	private Instant lockedAt;

	@Column(name = "last_error", columnDefinition = "TEXT")
	private String lastError;

	@Version
	@Column(nullable = false)
	private long version;

	public Job() {}

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public String getIdempotencyKey() { return idempotencyKey; }
	public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
	public JobType getJobType() { return jobType; }
	public void setJobType(JobType jobType) { this.jobType = jobType; }
	public String getPayload() { return payload; }
	public void setPayload(String payload) { this.payload = payload; }
	public int getPriority() { return priority; }
	public void setPriority(int priority) { this.priority = priority; }
	public JobStatus getStatus() { return status; }
	public void setStatus(JobStatus status) { this.status = status; }
	public int getAttempts() { return attempts; }
	public void setAttempts(int attempts) { this.attempts = attempts; }
	public int getMaxAttempts() { return maxAttempts; }
	public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
	public Instant getScheduledAt() { return scheduledAt; }
	public void setScheduledAt(Instant scheduledAt) { this.scheduledAt = scheduledAt; }
	public Instant getNextRunAt() { return nextRunAt; }
	public void setNextRunAt(Instant nextRunAt) { this.nextRunAt = nextRunAt; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
	public Instant getStartedAt() { return startedAt; }
	public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
	public Instant getCompletedAt() { return completedAt; }
	public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
	public String getLockedBy() { return lockedBy; }
	public void setLockedBy(String lockedBy) { this.lockedBy = lockedBy; }
	public Instant getLockedAt() { return lockedAt; }
	public void setLockedAt(Instant lockedAt) { this.lockedAt = lockedAt; }
	public String getLastError() { return lastError; }
	public void setLastError(String lastError) { this.lastError = lastError; }
	public long getVersion() { return version; }
}
