package com.taskforge.worker;

import com.taskforge.config.RabbitConfiguration;
import com.taskforge.entity.OutboxEvent;
import com.taskforge.repository.OutboxEventRepository;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("prod")
@ConditionalOnProperty(prefix = "taskforge.messaging.rabbit", name = "enabled",
		havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {
	private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
	private final OutboxEventRepository outbox;
	private final RabbitTemplate rabbit;

	public OutboxPublisher(OutboxEventRepository outbox, RabbitTemplate rabbit) {
		this.outbox = outbox;
		this.rabbit = rabbit;
	}

	@Scheduled(fixedDelayString = "${taskforge.outbox.poll-interval-ms:500}")
	@Transactional
	public void publishBatch() {
		for (OutboxEvent event : outbox.findByPublishedAtIsNullOrderByCreatedAtAsc(PageRequest.of(0, 100))) {
			try {
				String routingKey = event.getEventType().equals("JOB_DEAD_LETTER") ? "jobs.dlq" : "jobs.priority";
				rabbit.convertAndSend(RabbitConfiguration.EXCHANGE, routingKey, event.getPayload());
				event.setPublishedAt(Instant.now());
			} catch (AmqpException exception) {
				event.incrementAttempts();
				log.error("Unable to publish outbox event {}", event.getId(), exception);
			}
		}
	}
}
