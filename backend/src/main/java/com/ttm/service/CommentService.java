package com.ttm.service;

import com.ttm.dto.CommentDto;
import com.ttm.exception.ForbiddenException;
import com.ttm.exception.ResourceNotFoundException;
import com.ttm.model.ActivityLog;
import com.ttm.model.Project;
import com.ttm.model.Task;
import com.ttm.model.TaskComment;
import com.ttm.model.User;
import com.ttm.repository.ProjectRepository;
import com.ttm.repository.TaskCommentRepository;
import com.ttm.repository.TaskRepository;
import com.ttm.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CommentService {

    private final TaskCommentRepository taskCommentRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ActivityService activityService;

    public CommentService(TaskCommentRepository taskCommentRepository,
                          TaskRepository taskRepository,
                          ProjectRepository projectRepository,
                          UserRepository userRepository,
                          ActivityService activityService) {
        this.taskCommentRepository = taskCommentRepository;
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.activityService = activityService;
    }

    public CommentDto.CommentResponse addComment(String taskId, String userId, boolean isAdmin,
                                                 CommentDto.CreateRequest request) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        Project project = verifyAccess(task, userId, isAdmin);

        TaskComment comment = new TaskComment();
        comment.setTaskId(taskId);
        comment.setProjectId(project.getId());
        comment.setAuthorId(userId);
        comment.setContent(request.getContent().trim());
        TaskComment saved = taskCommentRepository.save(comment);

        activityService.log(project.getId(), taskId, userId, ActivityLog.Action.COMMENT_ADDED,
                "Commented on \"" + task.getTitle() + "\"", Map.of("commentId", saved.getId()));

        return toResponses(List.of(saved)).get(0);
    }

    public List<CommentDto.CommentResponse> getTaskComments(String taskId, String userId, boolean isAdmin) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
        verifyAccess(task, userId, isAdmin);
        return toResponses(taskCommentRepository.findByTaskIdOrderByCreatedAtAsc(taskId));
    }

    public CommentDto.CommentResponse updateComment(String taskId, String commentId, String userId, boolean isAdmin,
                                                    CommentDto.UpdateRequest request) {
        TaskComment comment = taskCommentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found"));
        if (!taskId.equals(comment.getTaskId())) {
            throw new ResourceNotFoundException("Comment not found on this task");
        }
        if (!isAdmin && !Objects.equals(comment.getAuthorId(), userId)) {
            throw new ForbiddenException("Only the comment author or admin can edit this comment");
        }
        comment.setContent(request.getContent().trim());
        comment.setEdited(true);
        comment.setUpdatedAt(LocalDateTime.now());
        return toResponses(List.of(taskCommentRepository.save(comment))).get(0);
    }

    public void deleteComment(String taskId, String commentId, String userId, boolean isAdmin) {
        TaskComment comment = taskCommentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found"));
        if (!taskId.equals(comment.getTaskId())) {
            throw new ResourceNotFoundException("Comment not found on this task");
        }
        Project project = projectRepository.findById(comment.getProjectId()).orElse(null);
        boolean canDelete = isAdmin
                || Objects.equals(comment.getAuthorId(), userId)
                || (project != null && Objects.equals(project.getOwnerId(), userId));
        if (!canDelete) {
            throw new ForbiddenException("You do not have permission to delete this comment");
        }
        taskCommentRepository.delete(comment);
    }

    private Project verifyAccess(Task task, String userId, boolean isAdmin) {
        Project project = projectRepository.findById(task.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!isAdmin && !project.hasMemberOrOwner(userId)) {
            throw new ForbiddenException("Access denied");
        }
        return project;
    }

    private List<CommentDto.CommentResponse> toResponses(List<TaskComment> comments) {
        if (comments.isEmpty()) return Collections.emptyList();

        Set<String> authorIds = comments.stream()
                .map(TaskComment::getAuthorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, User> usersById = userRepository.findAllById(authorIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        return comments.stream().map(c -> {
            CommentDto.CommentResponse dto = new CommentDto.CommentResponse();
            dto.setId(c.getId());
            dto.setTaskId(c.getTaskId());
            dto.setProjectId(c.getProjectId());
            dto.setAuthorId(c.getAuthorId());
            dto.setContent(c.getContent());
            dto.setEdited(c.isEdited());
            dto.setCreatedAt(c.getCreatedAt());
            dto.setUpdatedAt(c.getUpdatedAt());

            User author = usersById.get(c.getAuthorId());
            if (author != null) {
                dto.setAuthorName(author.getName());
                dto.setAuthorAvatarColor(author.getAvatarColor());
            }
            return dto;
        }).collect(Collectors.toList());
    }
}
