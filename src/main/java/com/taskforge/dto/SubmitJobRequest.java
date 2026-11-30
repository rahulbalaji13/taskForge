package com.taskforge.dto;

import com.taskforge.enums.JobType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;

public record SubmitJobRequest(
		@NotNull JobType jobType,
		@NotNull Map<String, Object> payload,
		@Min(1) @Max(10) Integer priority,
		@Min(1) @Max(20) Integer maxAttempts,
		Instant scheduledAt,
		@Size(max = 255) String idempotencyKey) {

	public int effectivePriority() { return priority == null ? 5 : priority; }
	public int effectiveMaxAttempts() { return maxAttempts == null ? 3 : maxAttempts; }
}
