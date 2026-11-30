package com.taskforge.worker;

import java.util.Map;
import java.util.UUID;

public record JobExecutionContext(UUID jobId, int attempt, Map<String, Object> payload) {}
