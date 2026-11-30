package com.taskforge.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
public class OutboxEvent {
	@Id
	private UUID id;
	@Column(name = "aggregate_id", nullable = false)
	private UUID aggregateId;
	@Column(name = "event_type", nullable = false)
	private String eventType;
	@Column(nullable = false, columnDefinition = "TEXT")
	private String payload;
	@Column(name = "created_at", nullable = false)
	private Instant createdAt;
	@Column(name = "published_at")
	private Instant publishedAt;
	@Column(nullable = false)
	private int attempts;

	protected OutboxEvent() {}

	public OutboxEvent(UUID aggregateId, String eventType, String payload, Instant createdAt) {
		this.id = UUID.randomUUID();
		this.aggregateId = aggregateId;
		this.eventType = eventType;
		this.payload = payload;
		this.createdAt = createdAt;
	}

	public UUID getId() { return id; }
	public UUID getAggregateId() { return aggregateId; }
	public String getEventType() { return eventType; }
	public String getPayload() { return payload; }
	public Instant getCreatedAt() { return createdAt; }
	public Instant getPublishedAt() { return publishedAt; }
	public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
	public int getAttempts() { return attempts; }
	public void incrementAttempts() { this.attempts++; }
}
