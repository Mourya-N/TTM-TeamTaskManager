package com.ttm.repository;

import com.ttm.model.TaskComment;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskCommentRepository extends MongoRepository<TaskComment, String> {
    List<TaskComment> findByTaskIdOrderByCreatedAtAsc(String taskId);
    List<TaskComment> findByTaskIdIn(List<String> taskIds);
    long countByTaskId(String taskId);
    void deleteByTaskId(String taskId);
    void deleteByProjectId(String projectId);
}
