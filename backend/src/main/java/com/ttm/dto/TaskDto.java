package com.ttm.dto;

import com.ttm.model.Task;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class TaskDto {

    public static class CreateRequest {
        @NotBlank(message = "Task title is required")
        @Size(min = 2, max = 200, message = "Title must be between 2 and 200 characters")
        private String title;

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        private String description;

        @NotBlank(message = "Project ID is required")
        private String projectId;

        private String assigneeId;
        private String priority = "MEDIUM";
        private LocalDate dueDate;
        private List<@Size(max = 30) String> tags;

        @Min(value = 0, message = "Estimated hours must be non-negative")
        private Double estimatedHours;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }

        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }

        public String getProjectId() { return projectId; }
        public void setProjectId(String projectId) { this.projectId = projectId; }

        public String getAssigneeId() { return assigneeId; }
        public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }

        public String getPriority() { return priority; }
        public void setPriority(String priority) { this.priority = priority; }

        public LocalDate getDueDate() { return dueDate; }
        public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

        public List<String> getTags() { return tags; }
        public void setTags(List<String> tags) { this.tags = tags; }

        public Double getEstimatedHours() { return estimatedHours; }
        public void setEstimatedHours(Double estimatedHours) { this.estimatedHours = estimatedHours; }
    }

    public static class UpdateRequest {
        @Size(min = 2, max = 200, message = "Title must be between 2 and 200 characters")
        private String title;

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        private String description;

        private String assigneeId;
        private String priority;
        private String status;
        private LocalDate dueDate;
        private List<@Size(max = 30) String> tags;

        @Min(value = 0, message = "Estimated hours must be non-negative")
        private Double estimatedHours;

        @Min(value = 0, message = "Logged hours must be non-negative")
        private Double loggedHours;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }

        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }

        public String getAssigneeId() { return assigneeId; }
        public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }

        public String getPriority() { return priority; }
        public void setPriority(String priority) { this.priority = priority; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public LocalDate getDueDate() { return dueDate; }
        public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

        public List<String> getTags() { return tags; }
        public void setTags(List<String> tags) { this.tags = tags; }

        public Double getEstimatedHours() { return estimatedHours; }
        public void setEstimatedHours(Double estimatedHours) { this.estimatedHours = estimatedHours; }

        public Double getLoggedHours() { return loggedHours; }
        public void setLoggedHours(Double loggedHours) { this.loggedHours = loggedHours; }
    }

    public static class SubtaskRequest {
        @NotBlank(message = "Subtask title is required")
        @Size(min = 1, max = 200, message = "Subtask title must be between 1 and 200 characters")
        private String title;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
    }

    public static class SubtaskUpdateRequest {
        private String title;
        private Boolean completed;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }

        public Boolean getCompleted() { return completed; }
        public void setCompleted(Boolean completed) { this.completed = completed; }
    }

    public static class PagedTaskResponse {
        private List<TaskResponse> content;
        private int page;
        private int size;
        private long totalElements;
        private int totalPages;

        public PagedTaskResponse(List<TaskResponse> content, int page, int size, long totalElements) {
            this.content = content;
            this.page = page;
            this.size = size;
            this.totalElements = totalElements;
            this.totalPages = size > 0 ? (int) Math.ceil((double) totalElements / size) : 1;
        }

        public List<TaskResponse> getContent() { return content; }
        public int getPage() { return page; }
        public int getSize() { return size; }
        public long getTotalElements() { return totalElements; }
        public int getTotalPages() { return totalPages; }
    }

    public static class TaskResponse {
        private String id;
        private String title;
        private String description;
        private String projectId;
        private String projectName;
        private String assigneeId;
        private String assigneeName;
        private String assigneeAvatarColor;
        private String createdById;
        private String createdByName;
        private String priority;
        private String status;
        private LocalDate dueDate;
        private boolean overdue;
        private List<String> tags;
        private List<Task.Subtask> subtasks;
        private int totalSubtasks;
        private int completedSubtasks;
        private long commentCount;
        private Double estimatedHours;
        private Double loggedHours;
        private LocalDateTime completedAt;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }

        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }

        public String getProjectId() { return projectId; }
        public void setProjectId(String projectId) { this.projectId = projectId; }

        public String getProjectName() { return projectName; }
        public void setProjectName(String projectName) { this.projectName = projectName; }

        public String getAssigneeId() { return assigneeId; }
        public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }

        public String getAssigneeName() { return assigneeName; }
        public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }

        public String getAssigneeAvatarColor() { return assigneeAvatarColor; }
        public void setAssigneeAvatarColor(String assigneeAvatarColor) { this.assigneeAvatarColor = assigneeAvatarColor; }

        public String getCreatedById() { return createdById; }
        public void setCreatedById(String createdById) { this.createdById = createdById; }

        public String getCreatedByName() { return createdByName; }
        public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }

        public String getPriority() { return priority; }
        public void setPriority(String priority) { this.priority = priority; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public LocalDate getDueDate() { return dueDate; }
        public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

        public boolean isOverdue() { return overdue; }
        public void setOverdue(boolean overdue) { this.overdue = overdue; }

        public List<String> getTags() { return tags; }
        public void setTags(List<String> tags) { this.tags = tags; }

        public List<Task.Subtask> getSubtasks() { return subtasks; }
        public void setSubtasks(List<Task.Subtask> subtasks) { this.subtasks = subtasks; }

        public int getTotalSubtasks() { return totalSubtasks; }
        public void setTotalSubtasks(int totalSubtasks) { this.totalSubtasks = totalSubtasks; }

        public int getCompletedSubtasks() { return completedSubtasks; }
        public void setCompletedSubtasks(int completedSubtasks) { this.completedSubtasks = completedSubtasks; }

        public long getCommentCount() { return commentCount; }
        public void setCommentCount(long commentCount) { this.commentCount = commentCount; }

        public Double getEstimatedHours() { return estimatedHours; }
        public void setEstimatedHours(Double estimatedHours) { this.estimatedHours = estimatedHours; }

        public Double getLoggedHours() { return loggedHours; }
        public void setLoggedHours(Double loggedHours) { this.loggedHours = loggedHours; }

        public LocalDateTime getCompletedAt() { return completedAt; }
        public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    }
}
