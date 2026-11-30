package com.taskforge.worker;

import com.taskforge.enums.JobType;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class StandardJobHandlers {
	private static final Logger log = LoggerFactory.getLogger(StandardJobHandlers.class);

	@Component
	static class ReportGeneration implements JobHandler {
		@Override public JobType supports() { return JobType.REPORT_GENERATION; }
		@Override public void execute(JobExecutionContext context) {
			log.info("Generated report for job {}", context.jobId());
		}
	}

	@Component
	static class BulkEmail implements JobHandler {
		@Override public JobType supports() { return JobType.BULK_EMAIL; }
		@Override public void execute(JobExecutionContext context) {
			log.info("Processed bulk email job {} with payload keys {}", context.jobId(), context.payload().keySet());
		}
	}

	@Component
	static class DocumentProcessing implements JobHandler {
		@Override public JobType supports() { return JobType.DOCUMENT_PROCESSING; }
		@Override public void execute(JobExecutionContext context) {
			log.info("Processed document for job {}", context.jobId());
		}
	}

	@Component
	static class AiInference implements JobHandler {
		@Override public JobType supports() { return JobType.AI_INFERENCE; }
		@Override public void execute(JobExecutionContext context) {
			log.info("Completed inference for job {}", context.jobId());
		}
	}

	@Component
	static class FailingTest implements JobHandler {
		private final int failures;
		FailingTest(@Value("${taskforge.handlers.failing-job-failures:2}") int failures) {
			this.failures = failures;
		}
		@Override public JobType supports() { return JobType.FAILING_TEST_JOB; }
		@Override public void execute(JobExecutionContext context) {
			if (context.attempt() <= failures) {
				throw new IllegalStateException("Configured test failure on attempt " + context.attempt());
			}
			log.info("Failing-test job {} succeeded after {} attempts", context.jobId(), context.attempt());
		}
	}
}
