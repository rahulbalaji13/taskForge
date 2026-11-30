package com.taskforge.util;

import java.util.concurrent.ThreadLocalRandom;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class RetryPolicy {
	private static final long MAX_BACKOFF_MS = 3_600_000L;
	private final long baseDelayMs;
	private final long maxJitterMs;

	public RetryPolicy(@Value("${taskforge.retry.base-delay-ms:1000}") long baseDelayMs,
			@Value("${taskforge.retry.max-jitter-ms:500}") long maxJitterMs) {
		if (baseDelayMs < 0 || maxJitterMs < 0 || maxJitterMs > 60_000) {
			throw new IllegalArgumentException("Retry delay settings must be non-negative and jitter at most 60000ms");
		}
		this.baseDelayMs = baseDelayMs;
		this.maxJitterMs = maxJitterMs;
	}

	public long delayFor(int attempts) {
		if (attempts < 1) throw new IllegalArgumentException("Attempt count must be positive");
		int exponent = Math.min(attempts, 20);
		long exponential = baseDelayMs > (MAX_BACKOFF_MS >> exponent)
				? MAX_BACKOFF_MS : Math.min(baseDelayMs << exponent, MAX_BACKOFF_MS);
		long jitter = maxJitterMs == 0 ? 0 : ThreadLocalRandom.current().nextLong(maxJitterMs + 1);
		return exponential + jitter;
	}
}
