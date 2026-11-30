package com.taskforge.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Configuration
@Profile("prod")
@ConditionalOnProperty(prefix = "taskforge.messaging.rabbit", name = "enabled",
		havingValue = "true", matchIfMissing = true)
@EnableRabbit
public class RabbitConfiguration {
	public static final String EXCHANGE = "taskforge.jobs.exchange";
	public static final String WORK_QUEUE = "taskforge.jobs.queue";
	public static final String DLQ = "taskforge.dlq";

	@Bean
	Declarables taskForgeQueues() {
		DirectExchange exchange = new DirectExchange(EXCHANGE, true, false);
		Queue workQueue = QueueBuilder.durable(WORK_QUEUE).maxPriority(10).build();
		Queue dlq = QueueBuilder.durable(DLQ).build();
		Binding workBinding = BindingBuilder.bind(workQueue).to(exchange).with("jobs.priority");
		Binding dlqBinding = BindingBuilder.bind(dlq).to(exchange).with("jobs.dlq");
		return new Declarables(exchange, workQueue, dlq, workBinding, dlqBinding);
	}
}
