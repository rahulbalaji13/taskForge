package com.taskforge.repository;

import com.taskforge.entity.Job;
import com.taskforge.enums.JobStatus;
import com.taskforge.enums.JobType;
import java.util.Optional;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobRepository extends JpaRepository<Job, UUID>, JpaSpecificationExecutor<Job> {
	Optional<Job> findByIdempotencyKey(String idempotencyKey);
	long countByIdempotencyKey(String idempotencyKey);
	long countByStatus(JobStatus status);
	long countByJobType(JobType jobType);
	Page<Job> findByStatus(JobStatus status, Pageable pageable);
	Page<Job> findByStatusOrderByCompletedAtDesc(JobStatus status, Pageable pageable);
	List<Job> findByStatusInAndNextRunAtLessThanEqualOrderByPriorityDescCreatedAtAsc(
			Collection<JobStatus> statuses, Instant now, Pageable pageable);
	List<Job> findByStatusAndLockedAtBefore(JobStatus status, Instant cutoff);

	@Modifying
	@Query("update Job j set j.status = :running, j.lockedBy = :worker, j.lockedAt = :now, "
			+ "j.startedAt = :now, j.attempts = j.attempts + 1, j.version = j.version + 1 "
			+ "where j.id = :id and j.status in :eligible and j.nextRunAt <= :now")
	int claim(@Param("id") UUID id, @Param("running") JobStatus running,
			@Param("worker") String worker, @Param("now") Instant now,
			@Param("eligible") Collection<JobStatus> eligible);

	@Modifying
	@Query("update Job j set j.status = :status, j.nextRunAt = :nextRun, j.lockedBy = null, j.lockedAt = null, "
			+ "j.lastError = :error, j.completedAt = :completed, j.version = j.version + 1 "
			+ "where j.id = :id and j.status = :running and j.lockedBy = :worker")
	int finish(@Param("id") UUID id, @Param("running") JobStatus running,
			@Param("worker") String worker, @Param("status") JobStatus status,
			@Param("nextRun") Instant nextRun, @Param("error") String error,
			@Param("completed") Instant completed);

	@Modifying
	@Query("update Job j set j.status = :status, j.nextRunAt = :nextRun, j.lockedBy = null, j.lockedAt = null, "
			+ "j.lastError = :error, j.completedAt = :completed, j.version = j.version + 1 "
			+ "where j.id = :id and j.status = :running "
			+ "and j.lockedBy = :worker and j.lockedAt < :cutoff")
	int recover(@Param("id") UUID id, @Param("running") JobStatus running,
			@Param("worker") String worker, @Param("cutoff") Instant cutoff,
			@Param("status") JobStatus status, @Param("nextRun") Instant nextRun,
			@Param("error") String error, @Param("completed") Instant completed);
}
