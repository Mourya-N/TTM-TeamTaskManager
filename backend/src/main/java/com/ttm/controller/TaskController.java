package com.ttm.controller;

import com.ttm.dto.CommentDto;
import com.ttm.dto.TaskDto;
import com.ttm.security.SecurityUtils;
import com.ttm.security.UserPrincipal;
import com.ttm.service.CommentService;
import com.ttm.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;
    private final CommentService commentService;

    public TaskController(TaskService taskService, CommentService commentService) {
        this.taskService = taskService;
        this.commentService = commentService;
    }

    @PostMapping
    public ResponseEntity<TaskDto.TaskResponse> createTask(
            @Valid @RequestBody TaskDto.CreateRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.createTask(principal.getId(), principal.isAdmin(), request));
    }

    @GetMapping
    public ResponseEntity<TaskDto.PagedTaskResponse> searchTasks(
            @RequestParam(required = false) String projectId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String assigneeId,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueBefore,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueAfter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(taskService.searchTasks(
                principal.getId(), principal.isAdmin(),
                projectId, status, priority, assigneeId, tag, overdue, search,
                dueBefore, dueAfter, page, size, sortBy, sortDir));
    }

    @GetMapping("/project/{projectId}")
    public ResponseEntity<List<TaskDto.TaskResponse>> getProjectTasks(@PathVariable String projectId) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(taskService.getProjectTasks(projectId, principal.getId(), principal.isAdmin()));
    }

    @GetMapping("/my")
    public ResponseEntity<List<TaskDto.TaskResponse>> getMyTasks() {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(taskService.getMyTasks(principal.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TaskDto.TaskResponse> getTask(@PathVariable String id) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(taskService.getTask(id, principal.getId(), principal.isAdmin()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TaskDto.TaskResponse> updateTask(
            @PathVariable String id,
            @Valid @RequestBody TaskDto.UpdateRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(taskService.updateTask(id, principal.getId(), principal.isAdmin(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteTask(@PathVariable String id) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        taskService.deleteTask(id, principal.getId(), principal.isAdmin());
        return ResponseEntity.ok(Map.of("message", "Task deleted successfully"));
    }

    // ---- Subtasks ----

    @PostMapping("/{id}/subtasks")
    public ResponseEntity<TaskDto.TaskResponse> addSubtask(
            @PathVariable String id,
            @Valid @RequestBody TaskDto.SubtaskRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.addSubtask(id, principal.getId(), principal.isAdmin(), request));
    }

    @PatchMapping("/{id}/subtasks/{subtaskId}")
    public ResponseEntity<TaskDto.TaskResponse> updateSubtask(
            @PathVariable String id,
            @PathVariable String subtaskId,
            @Valid @RequestBody TaskDto.SubtaskUpdateRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(
                taskService.updateSubtask(id, subtaskId, principal.getId(), principal.isAdmin(), request));
    }

    @DeleteMapping("/{id}/subtasks/{subtaskId}")
    public ResponseEntity<TaskDto.TaskResponse> deleteSubtask(
            @PathVariable String id,
            @PathVariable String subtaskId) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(taskService.deleteSubtask(id, subtaskId, principal.getId(), principal.isAdmin()));
    }

    // ---- Comments ----

    @PostMapping("/{id}/comments")
    public ResponseEntity<CommentDto.CommentResponse> addComment(
            @PathVariable String id,
            @Valid @RequestBody CommentDto.CreateRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(commentService.addComment(id, principal.getId(), principal.isAdmin(), request));
    }

    @GetMapping("/{id}/comments")
    public ResponseEntity<List<CommentDto.CommentResponse>> getComments(@PathVariable String id) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(commentService.getTaskComments(id, principal.getId(), principal.isAdmin()));
    }

    @PutMapping("/{id}/comments/{commentId}")
    public ResponseEntity<CommentDto.CommentResponse> updateComment(
            @PathVariable String id,
            @PathVariable String commentId,
            @Valid @RequestBody CommentDto.UpdateRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(
                commentService.updateComment(id, commentId, principal.getId(), principal.isAdmin(), request));
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    public ResponseEntity<Map<String, String>> deleteComment(
            @PathVariable String id,
            @PathVariable String commentId) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        commentService.deleteComment(id, commentId, principal.getId(), principal.isAdmin());
        return ResponseEntity.ok(Map.of("message", "Comment deleted successfully"));
    }
}
