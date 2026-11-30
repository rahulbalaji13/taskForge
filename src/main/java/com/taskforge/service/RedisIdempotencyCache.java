package com.taskforge.service;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
public class RedisIdempotencyCache implements IdempotencyCache {
	private static final Logger log = LoggerFactory.getLogger(RedisIdempotencyCache.class);
	private final StringRedisTemplate redis;
	private final ConcurrentHashMap<String, UUID> fallback = new ConcurrentHashMap<>();

	public RedisIdempotencyCache(StringRedisTemplate redis) { this.redis = redis; }

	@Override
	public Optional<UUID> get(String key) {
		try {
			String value = redis.opsForValue().get("taskforge:idempotency:" + key);
			if (value != null) return Optional.of(UUID.fromString(value));
		} catch (DataAccessException | IllegalArgumentException exception) {
			log.warn("Redis idempotency lookup failed; using local cache: {}", exception.getMessage());
		}
		return Optional.ofNullable(fallback.get(key));
	}

	@Override
	public void put(String key, UUID jobId) {
		fallback.put(key, jobId);
		try {
			redis.opsForValue().set("taskforge:idempotency:" + key, jobId.toString());
		} catch (DataAccessException exception) {
			log.warn("Redis idempotency update failed; using local cache: {}", exception.getMessage());
		}
	}
}
