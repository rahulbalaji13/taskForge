package com.taskforge.service;

public interface ApiRateLimiter {
	boolean allow(String clientId);
}
