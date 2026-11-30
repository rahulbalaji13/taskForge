package com.taskforge.scheduler;

import com.taskforge.entity.Job;
import com.taskforge.entity.WorkerNode;
import com.taskforge.repository.WorkerNodeRepository;
import com.taskforge.worker.JobExecutionService;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class CrashRecoverySweeper {
	private final JobExecutionService execution;
	private final WorkerNodeRepository workers;
	private final int staleAfterSeconds;

	public CrashRecoverySweeper(JobExecutionService execution, WorkerNodeRepository workers,
			@Value("${taskforge.worker.stale-after-seconds:30}") int staleAfterSeconds) {
		this.execution = execution;
		this.workers = workers;
		this.staleAfterSeconds = staleAfterSeconds;
	}

	@Scheduled(fixedDelayString = "${taskforge.worker.heartbeat-interval-ms:5000}")
	public void recoverStaleJobs() {
		Instant lockedBefore = Instant.now().minusSeconds(staleAfterSeconds);
		for (Job job : execution.staleJobs(lockedBefore)) {
			WorkerNode node = workers.findById(job.getLockedBy()).orElse(null);
			if (node == null || node.getLastHeartbeatAt().isBefore(lockedBefore)) {
				execution.recoverStale(job.getId(), job.getLockedBy(), lockedBefore,
						job.getAttempts() >= job.getMaxAttempts());
			}
		}
	}
}
