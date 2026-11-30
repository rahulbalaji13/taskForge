package com.taskforge.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;

public interface WorkerNodeRepository extends JpaRepository<com.taskforge.entity.WorkerNode, String> {
	long countByStatus(com.taskforge.entity.WorkerNode.Status status);
	long countByStatusAndLastHeartbeatAtAfter(com.taskforge.entity.WorkerNode.Status status, Instant heartbeatAfter);
}
