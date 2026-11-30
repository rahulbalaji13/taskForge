package com.taskforge.dto;

import com.taskforge.enums.JobStatus;
import java.util.Map;

public record MetricsSummaryResponse(long total, Map<JobStatus, Long> countsByStatus,
		long activeWorkers, double averageExecutionLatencyMs, double failureRate) {}
