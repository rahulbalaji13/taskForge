package com.taskforge.service;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!prod")
public class LocalIdempotencyCache implements IdempotencyCache {
	private final ConcurrentHashMap<String, UUID> entries = new ConcurrentHashMap<>();
	@Override public Optional<UUID> get(String key) { return Optional.ofNullable(entries.get(key)); }
	@Override public void put(String key, UUID jobId) { entries.put(key, jobId); }
}
