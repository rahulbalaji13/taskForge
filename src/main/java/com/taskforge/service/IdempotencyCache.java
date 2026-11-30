package com.taskforge.service;

import java.util.Optional;
import java.util.UUID;

public interface IdempotencyCache {
	Optional<UUID> get(String key);
	void put(String key, UUID jobId);
}
