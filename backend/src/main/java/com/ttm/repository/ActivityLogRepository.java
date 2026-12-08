package com.ttm.repository;

import com.ttm.model.ActivityLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ActivityLogRepository extends MongoRepository<ActivityLog, String> {
    List<ActivityLog> findByProjectIdOrderByCreatedAtDesc(String projectId, Pageable pageable);
    List<ActivityLog> findByProjectIdInOrderByCreatedAtDesc(List<String> projectIds, Pageable pageable);
    List<ActivityLog> findByActorIdOrderByCreatedAtDesc(String actorId, Pageable pageable);
    void deleteByProjectId(String projectId);
}
