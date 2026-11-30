package com.taskforge;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.taskforge.worker.OutboxPublisher;
import com.taskforge.worker.RabbitJobListener;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
		"spring.profiles.active=prod",
		"spring.datasource.url=jdbc:h2:mem:taskforge-no-rabbit;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"taskforge.messaging.rabbit.enabled=false",
		"management.health.redis.enabled=false"
})
class RabbitMqOptionalProfileTests {
	@Autowired ApplicationContext context;

	@Test
	void productionProfileStartsWithoutRabbitBeansWhenRabbitIsDisabled() {
		assertTrue(context.getBeansOfType(OutboxPublisher.class).isEmpty());
		assertTrue(context.getBeansOfType(RabbitJobListener.class).isEmpty());
	}
}
