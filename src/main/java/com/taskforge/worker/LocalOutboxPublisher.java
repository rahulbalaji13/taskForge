package com.taskforge.worker;

import com.taskforge.entity.OutboxEvent;
import com.taskforge.repository.OutboxEventRepository;
import java.time.Instant;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!prod")
public class LocalOutboxPublisher {
	private final OutboxEventRepository outbox;

	public LocalOutboxPublisher(OutboxEventRepository outbox) { this.outbox = outbox; }

	@Scheduled(fixedDelayString = "${taskforge.outbox.poll-interval-ms:500}")
	@Transactional
	public void markLocalEventsPublished() {
		for (OutboxEvent event : outbox.findByPublishedAtIsNullOrderByCreatedAtAsc(PageRequest.of(0, 100))) {
			event.setPublishedAt(Instant.now());
		}
	}
}
