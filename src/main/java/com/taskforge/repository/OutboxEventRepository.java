package com.taskforge.repository;

import com.taskforge.entity.OutboxEvent;
import java.util.UUID;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
	List<OutboxEvent> findByPublishedAtIsNullOrderByCreatedAtAsc(PageRequest pageRequest);
	long countByAggregateId(UUID aggregateId);
}
