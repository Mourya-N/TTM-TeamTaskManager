package com.ttm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class CommentDto {

    public static class CreateRequest {
        @NotBlank(message = "Comment content is required")
        @Size(min = 1, max = 2000, message = "Comment must be between 1 and 2000 characters")
        private String content;

        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }

    public static class UpdateRequest {
        @NotBlank(message = "Comment content is required")
        @Size(min = 1, max = 2000, message = "Comment must be between 1 and 2000 characters")
        private String content;

        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }

    public static class CommentResponse {
        private String id;
        private String taskId;
        private String projectId;
        private String authorId;
        private String authorName;
        private String authorAvatarColor;
        private String content;
        private boolean edited;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }

        public String getProjectId() { return projectId; }
        public void setProjectId(String projectId) { this.projectId = projectId; }

        public String getAuthorId() { return authorId; }
        public void setAuthorId(String authorId) { this.authorId = authorId; }

        public String getAuthorName() { return authorName; }
        public void setAuthorName(String authorName) { this.authorName = authorName; }

        public String getAuthorAvatarColor() { return authorAvatarColor; }
        public void setAuthorAvatarColor(String authorAvatarColor) { this.authorAvatarColor = authorAvatarColor; }

        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }

        public boolean isEdited() { return edited; }
        public void setEdited(boolean edited) { this.edited = edited; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    }
}
