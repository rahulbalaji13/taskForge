package com.taskforge.service;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!prod")
public class LocalApiRateLimiter implements ApiRateLimiter {
	private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
	private final int limit;

	public LocalApiRateLimiter(@Value("${taskforge.rate-limit.requests-per-minute:300}") int limit) {
		this.limit = limit;
	}

	@Override
	public boolean allow(String clientId) {
		long minute = Instant.now().getEpochSecond() / 60;
		return windows.compute(clientId, (key, current) -> current == null || current.minute != minute
				? new Window(minute, 1) : new Window(minute, current.count + 1)).count <= limit;
	}

	private record Window(long minute, int count) {}
}
