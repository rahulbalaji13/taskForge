package com.taskforge.controller;

import com.taskforge.dto.JobResponse;
import com.taskforge.dto.JobSummaryResponse;
import com.taskforge.dto.MetricsSummaryResponse;
import com.taskforge.dto.SubmitJobRequest;
import com.taskforge.enums.JobStatus;
import com.taskforge.enums.JobType;
import com.taskforge.service.JobService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1")
public class JobController {
	private final JobService jobs;

	public JobController(JobService jobs) { this.jobs = jobs; }

	@PostMapping("/jobs")
	@ResponseStatus(HttpStatus.CREATED)
	public JobResponse submit(@Valid @RequestBody SubmitJobRequest request,
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
		return jobs.submit(request, idempotencyKey);
	}

	@PostMapping("/jobs/batch")
	@ResponseStatus(HttpStatus.CREATED)
	public List<JobResponse> submitBatch(@RequestBody @NotEmpty @Size(max = 1000) List<@Valid SubmitJobRequest> requests) {
		return requests.stream().map(request -> jobs.submit(request, null)).toList();
	}

	@GetMapping("/jobs")
	public Page<JobSummaryResponse> list(@RequestParam(required = false) JobStatus status,
			@RequestParam(required = false) JobType jobType,
			@RequestParam(required = false) Integer minPriority,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		if (page < 0 || size < 1 || size > 200 || (minPriority != null && (minPriority < 1 || minPriority > 10))) {
			throw new IllegalArgumentException("Invalid pagination or minPriority value");
		}
		Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
		return jobs.list(status, jobType, minPriority, pageable);
	}

	@GetMapping("/jobs/{id}")
	public JobResponse get(@PathVariable UUID id) { return jobs.get(id); }

	@PostMapping("/jobs/{id}/cancel")
	public JobResponse cancel(@PathVariable UUID id) { return jobs.cancel(id); }

	@PostMapping("/jobs/{id}/replay")
	public JobResponse replay(@PathVariable UUID id) { return jobs.replay(id); }

	@GetMapping("/metrics/summary")
	public MetricsSummaryResponse metrics() { return jobs.metrics(); }
}
