package com.taskforge.worker;

import com.taskforge.config.RabbitConfiguration;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@Profile("prod")
@ConditionalOnProperty(prefix = "taskforge.messaging.rabbit", name = "enabled",
		havingValue = "true", matchIfMissing = true)
public class RabbitJobListener {
	private final WorkerEngine workers;

	public RabbitJobListener(WorkerEngine workers) { this.workers = workers; }

	@RabbitListener(queues = RabbitConfiguration.WORK_QUEUE)
	public void dispatch(String jobId) {
		workers.dispatch();
	}
}
