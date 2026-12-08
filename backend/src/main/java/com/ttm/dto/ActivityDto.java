package com.ttm.dto;

import java.time.LocalDateTime;
import java.util.Map;

public class ActivityDto {

    public static class ActivityResponse {
        private String id;
        private String projectId;
        private String taskId;
        private String actorId;
        private String actorName;
        private String actorAvatarColor;
        private String action;
        private String summary;
        private Map<String, Object> metadata;
        private LocalDateTime createdAt;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getProjectId() { return projectId; }
        public void setProjectId(String projectId) { this.projectId = projectId; }

        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }

        public String getActorId() { return actorId; }
        public void setActorId(String actorId) { this.actorId = actorId; }

        public String getActorName() { return actorName; }
        public void setActorName(String actorName) { this.actorName = actorName; }

        public String getActorAvatarColor() { return actorAvatarColor; }
        public void setActorAvatarColor(String actorAvatarColor) { this.actorAvatarColor = actorAvatarColor; }

        public String getAction() { return action; }
        public void setAction(String action) { this.action = action; }

        public String getSummary() { return summary; }
        public void setSummary(String summary) { this.summary = summary; }

        public Map<String, Object> getMetadata() { return metadata; }
        public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    }
}
