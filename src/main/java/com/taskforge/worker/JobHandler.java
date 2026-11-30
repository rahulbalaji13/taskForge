package com.taskforge.worker;

import com.taskforge.enums.JobType;

public interface JobHandler {
	JobType supports();
	void execute(JobExecutionContext context) throws Exception;
}
