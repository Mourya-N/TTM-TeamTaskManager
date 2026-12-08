package com.ttm.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.Map;

@Document(collection = "activity_logs")
public class ActivityLog {

    @Id
    private String id;

    @Indexed
    private String projectId;

    private String taskId;

    @Indexed
    private String actorId;

    private Action action;
    private String summary;
    private Map<String, Object> metadata;

    @Indexed
    private LocalDateTime createdAt = LocalDateTime.now();

    public enum Action {
        PROJECT_CREATED,
        PROJECT_UPDATED,
        PROJECT_DELETED,
        MEMBER_ADDED,
        MEMBER_REMOVED,
        TASK_CREATED,
        TASK_UPDATED,
        TASK_STATUS_CHANGED,
        TASK_ASSIGNED,
        TASK_DELETED,
        COMMENT_ADDED,
        SUBTASK_UPDATED,
        USER_ROLE_CHANGED,
        USER_STATUS_CHANGED,
        PASSWORD_CHANGED
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }

    public String getActorId() { return actorId; }
    public void setActorId(String actorId) { this.actorId = actorId; }

    public Action getAction() { return action; }
    public void setAction(Action action) { this.action = action; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
