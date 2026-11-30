package com.taskforge.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "worker_nodes")
public class WorkerNode {
	public enum Status { ACTIVE, STOPPED }

	@Id
	private String id;
	@Column(name = "host_name", nullable = false)
	private String hostName;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Status status;
	@Column(name = "started_at", nullable = false)
	private Instant startedAt;
	@Column(name = "last_heartbeat_at", nullable = false)
	private Instant lastHeartbeatAt;

	protected WorkerNode() {}

	public WorkerNode(String id, String hostName, Instant now) {
		this.id = id;
		this.hostName = hostName;
		this.status = Status.ACTIVE;
		this.startedAt = now;
		this.lastHeartbeatAt = now;
	}

	public String getId() { return id; }
	public String getHostName() { return hostName; }
	public Status getStatus() { return status; }
	public void setStatus(Status status) { this.status = status; }
	public Instant getStartedAt() { return startedAt; }
	public Instant getLastHeartbeatAt() { return lastHeartbeatAt; }
	public void setLastHeartbeatAt(Instant lastHeartbeatAt) { this.lastHeartbeatAt = lastHeartbeatAt; }
}
