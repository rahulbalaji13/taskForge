package com.taskforge.dto;

import com.taskforge.enums.JobStatus;
import com.taskforge.enums.JobType;
import java.time.Instant;
import java.util.UUID;

public record JobSummaryResponse(UUID id, JobType jobType, int priority, JobStatus status,
		int attempts, int maxAttempts, Instant createdAt, String lastError) {}
