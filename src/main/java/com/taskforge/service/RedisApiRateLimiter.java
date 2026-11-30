package com.taskforge.service;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class RedisApiRateLimiter implements ApiRateLimiter {
	private static final Logger log = LoggerFactory.getLogger(RedisApiRateLimiter.class);
	private final StringRedisTemplate redis;
	private final LocalApiRateLimiter fallback;
	private final int limit;

	public RedisApiRateLimiter(StringRedisTemplate redis,
			@Value("${taskforge.rate-limit.requests-per-minute:300}") int limit) {
		this.redis = redis;
		this.limit = limit;
		this.fallback = new LocalApiRateLimiter(limit);
	}

	@Override
	public boolean allow(String clientId) {
		String key = "taskforge:rate:" + clientId + ":" + (System.currentTimeMillis() / 60_000L);
		try {
			Long count = redis.opsForValue().increment(key);
			if (count != null && count == 1) redis.expire(key, Duration.ofMinutes(2));
			return count != null && count <= limit;
		} catch (DataAccessException exception) {
			log.warn("Redis API rate limit failed; using local limiter: {}", exception.getMessage());
			return fallback.allow(clientId);
		}
	}
}
