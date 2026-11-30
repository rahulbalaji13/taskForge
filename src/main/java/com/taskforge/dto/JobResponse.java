package com.taskforge.dto;

import com.taskforge.enums.JobStatus;
import com.taskforge.enums.JobType;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record JobResponse(UUID id, JobType jobType, Map<String, Object> payload, int priority,
		JobStatus status, int attempts, int maxAttempts, Instant scheduledAt, Instant nextRunAt,
		Instant createdAt, Instant startedAt, Instant completedAt, String lastError) {}
