package com.ttm.service;

import com.ttm.dto.TaskDto;
import com.ttm.exception.BadRequestException;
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
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final MongoTemplate mongoTemplate;
    private final ActivityService activityService;

    public TaskService(TaskRepository taskRepository,
                       ProjectRepository projectRepository,
                       UserRepository userRepository,
                       TaskCommentRepository taskCommentRepository,
                       MongoTemplate mongoTemplate,
                       ActivityService activityService) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.taskCommentRepository = taskCommentRepository;
        this.mongoTemplate = mongoTemplate;
        this.activityService = activityService;
    }

    public TaskDto.TaskResponse createTask(String creatorId, boolean isAdmin, TaskDto.CreateRequest request) {
        Project project = projectRepository.findById(request.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!isAdmin && !project.hasMemberOrOwner(creatorId)) {
            throw new ForbiddenException("You are not a member of this project");
        }

        Task task = new Task();
        task.setTitle(request.getTitle().trim());
        task.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        task.setProjectId(project.getId());
        task.setCreatedById(creatorId);
        task.setAssigneeId(validateAssignee(request.getAssigneeId(), project));
        task.setPriority(parsePriority(request.getPriority() != null ? request.getPriority() : "MEDIUM"));
        task.setDueDate(request.getDueDate());
        task.setEstimatedHours(request.getEstimatedHours());
        if (request.getTags() != null) {
            task.setTags(sanitizeTags(request.getTags()));
        }

        Task saved = taskRepository.save(task);
        activityService.log(project.getId(), saved.getId(), creatorId, ActivityLog.Action.TASK_CREATED,
                "Created task \"" + saved.getTitle() + "\"",
                Map.of("priority", saved.getPriority().name()));
        return toResponse(saved);
    }

    public List<TaskDto.TaskResponse> getProjectTasks(String projectId, String userId, boolean isAdmin) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!isAdmin && !project.hasMemberOrOwner(userId)) {
            throw new ForbiddenException("Access denied");
        }
        return toResponses(taskRepository.findByProjectId(projectId));
    }

    public List<TaskDto.TaskResponse> getMyTasks(String userId) {
        return toResponses(taskRepository.findByAssigneeId(userId));
    }

    public TaskDto.TaskResponse getTask(String taskId, String userId, boolean isAdmin) {
        Task task = findTaskOrThrow(taskId);
        if (!isAdmin) {
            Project project = projectRepository.findById(task.getProjectId())
                    .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
            if (!project.hasMemberOrOwner(userId)) {
                throw new ForbiddenException("Access denied");
            }
        }
        return toResponse(task);
    }

    public TaskDto.PagedTaskResponse searchTasks(String userId, boolean isAdmin,
                                                 String projectId, String status, String priority,
                                                 String assigneeId, String tag, Boolean overdue,
                                                 String search, LocalDate dueBefore, LocalDate dueAfter,
                                                 int page, int size, String sortBy, String sortDir) {
        List<Criteria> criteriaList = new ArrayList<>();

        if (projectId != null && !projectId.isBlank()) {
            Project project = projectRepository.findById(projectId)
                    .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
            if (!isAdmin && !project.hasMemberOrOwner(userId)) {
                throw new ForbiddenException("Access denied");
            }
            criteriaList.add(Criteria.where("projectId").is(projectId));
        } else if (!isAdmin) {
            List<String> accessibleProjectIds = projectRepository
                    .findByOwnerIdOrMemberIdsContaining(userId, userId)
                    .stream().map(Project::getId).toList();
            if (accessibleProjectIds.isEmpty()) {
                return new TaskDto.PagedTaskResponse(Collections.emptyList(), page, size, 0);
            }
            criteriaList.add(Criteria.where("projectId").in(accessibleProjectIds));
        }

        if (status != null && !status.isBlank()) {
            criteriaList.add(Criteria.where("status").is(parseStatus(status)));
        }
        if (priority != null && !priority.isBlank()) {
            criteriaList.add(Criteria.where("priority").is(parsePriority(priority)));
        }
        if (assigneeId != null && !assigneeId.isBlank()) {
            criteriaList.add(Criteria.where("assigneeId").is(assigneeId));
        }
        if (tag != null && !tag.isBlank()) {
            criteriaList.add(Criteria.where("tags").is(tag.trim()));
        }
        if (Boolean.TRUE.equals(overdue)) {
            criteriaList.add(Criteria.where("dueDate").lt(LocalDate.now()));
            criteriaList.add(Criteria.where("status").ne(Task.Status.DONE));
        }
        if (dueBefore != null && dueAfter != null) {
            criteriaList.add(Criteria.where("dueDate").gte(dueAfter).lte(dueBefore));
        } else if (dueBefore != null) {
            criteriaList.add(Criteria.where("dueDate").lte(dueBefore));
        } else if (dueAfter != null) {
            criteriaList.add(Criteria.where("dueDate").gte(dueAfter));
        }
        if (search != null && !search.isBlank()) {
            String safeRegex = Pattern.quote(search.trim());
            criteriaList.add(new Criteria().orOperator(
                    Criteria.where("title").regex(safeRegex, "i"),
                    Criteria.where("description").regex(safeRegex, "i")
            ));
        }

        Query query = new Query();
        if (!criteriaList.isEmpty()) {
            query.addCriteria(new Criteria().andOperator(criteriaList.toArray(new Criteria[0])));
        }

        long total = mongoTemplate.count(query, Task.class);

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String safeSortField = switch (sortBy == null ? "createdAt" : sortBy) {
            case "dueDate", "priority", "status", "updatedAt", "title", "createdAt" -> sortBy;
            default -> "createdAt";
        };
        query.with(Sort.by(direction, safeSortField));
        query.skip((long) safePage * safeSize).limit(safeSize);

        List<Task> tasks = mongoTemplate.find(query, Task.class);
        return new TaskDto.PagedTaskResponse(toResponses(tasks), safePage, safeSize, total);
    }

    public TaskDto.TaskResponse updateTask(String taskId, String userId, boolean isAdmin,
                                           TaskDto.UpdateRequest request) {
        Task task = findTaskOrThrow(taskId);
        Project project = projectRepository.findById(task.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        boolean hasAccess = isAdmin
                || Objects.equals(task.getCreatedById(), userId)
                || Objects.equals(task.getAssigneeId(), userId)
                || Objects.equals(project.getOwnerId(), userId);
        if (!hasAccess) {
            throw new ForbiddenException("Access denied");
        }

        Task.Status previousStatus = task.getStatus();
        String previousAssignee = task.getAssigneeId();

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            task.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) {
            task.setDescription(request.getDescription().trim());
        }
        if (request.getAssigneeId() != null) {
            task.setAssigneeId(validateAssignee(request.getAssigneeId(), project));
        }
        if (request.getPriority() != null && !request.getPriority().isBlank()) {
            task.setPriority(parsePriority(request.getPriority()));
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            Task.Status newStatus = parseStatus(request.getStatus());
            task.setStatus(newStatus);
            if (newStatus == Task.Status.DONE && previousStatus != Task.Status.DONE) {
                task.setCompletedAt(LocalDateTime.now());
            } else if (newStatus != Task.Status.DONE) {
                task.setCompletedAt(null);
            }
        }
        if (request.getDueDate() != null) {
            task.setDueDate(request.getDueDate());
        }
        if (request.getTags() != null) {
            task.setTags(sanitizeTags(request.getTags()));
        }
        if (request.getEstimatedHours() != null) {
            task.setEstimatedHours(request.getEstimatedHours());
        }
        if (request.getLoggedHours() != null) {
            task.setLoggedHours(request.getLoggedHours());
        }
        task.setUpdatedAt(LocalDateTime.now());
        Task saved = taskRepository.save(task);

        if (previousStatus != saved.getStatus()) {
            activityService.log(project.getId(), saved.getId(), userId, ActivityLog.Action.TASK_STATUS_CHANGED,
                    "Moved \"" + saved.getTitle() + "\" from " + previousStatus + " to " + saved.getStatus(),
                    Map.of("from", previousStatus.name(), "to", saved.getStatus().name()));
        } else if (!Objects.equals(previousAssignee, saved.getAssigneeId())) {
            activityService.log(project.getId(), saved.getId(), userId, ActivityLog.Action.TASK_ASSIGNED,
                    "Updated assignee on \"" + saved.getTitle() + "\"",
                    Map.of("assigneeId", saved.getAssigneeId() != null ? saved.getAssigneeId() : "UNASSIGNED"));
        } else {
            activityService.log(project.getId(), saved.getId(), userId, ActivityLog.Action.TASK_UPDATED,
                    "Updated task \"" + saved.getTitle() + "\"", Map.of());
        }

        return toResponse(saved);
    }

    public TaskDto.TaskResponse addSubtask(String taskId, String userId, boolean isAdmin,
                                           TaskDto.SubtaskRequest request) {
        Task task = findTaskOrThrow(taskId);
        Project project = verifyTaskProjectMember(task, userId, isAdmin);

        if (task.getSubtasks() == null) {
            task.setSubtasks(new ArrayList<>());
        }
        if (task.getSubtasks().size() >= 50) {
            throw new BadRequestException("Maximum of 50 subtasks per task reached");
        }
        task.getSubtasks().add(new Task.Subtask(request.getTitle().trim()));
        task.setUpdatedAt(LocalDateTime.now());
        Task saved = taskRepository.save(task);

        activityService.log(project.getId(), saved.getId(), userId, ActivityLog.Action.SUBTASK_UPDATED,
                "Added subtask on \"" + saved.getTitle() + "\"", Map.of());
        return toResponse(saved);
    }

    public TaskDto.TaskResponse updateSubtask(String taskId, String subtaskId, String userId, boolean isAdmin,
                                              TaskDto.SubtaskUpdateRequest request) {
        Task task = findTaskOrThrow(taskId);
        Project project = verifyTaskProjectMember(task, userId, isAdmin);

        Task.Subtask subtask = task.getSubtasks() == null ? null : task.getSubtasks().stream()
                .filter(s -> subtaskId.equals(s.getId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Subtask not found"));

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            subtask.setTitle(request.getTitle().trim());
        }
        if (request.getCompleted() != null) {
            subtask.setCompleted(request.getCompleted());
        }
        task.setUpdatedAt(LocalDateTime.now());
        Task saved = taskRepository.save(task);

        activityService.log(project.getId(), saved.getId(), userId, ActivityLog.Action.SUBTASK_UPDATED,
                "Updated subtask on \"" + saved.getTitle() + "\"", Map.of("subtaskId", subtaskId));
        return toResponse(saved);
    }

    public TaskDto.TaskResponse deleteSubtask(String taskId, String subtaskId, String userId, boolean isAdmin) {
        Task task = findTaskOrThrow(taskId);
        Project project = verifyTaskProjectMember(task, userId, isAdmin);

        boolean removed = task.getSubtasks() != null && task.getSubtasks().removeIf(s -> subtaskId.equals(s.getId()));
        if (!removed) {
            throw new ResourceNotFoundException("Subtask not found");
        }
        task.setUpdatedAt(LocalDateTime.now());
        Task saved = taskRepository.save(task);

        activityService.log(project.getId(), saved.getId(), userId, ActivityLog.Action.SUBTASK_UPDATED,
                "Removed subtask from \"" + saved.getTitle() + "\"", Map.of("subtaskId", subtaskId));
        return toResponse(saved);
    }

    public void deleteTask(String taskId, String userId, boolean isAdmin) {
        Task task = findTaskOrThrow(taskId);
        Project project = projectRepository.findById(task.getProjectId()).orElse(null);
        boolean canDelete = isAdmin
                || Objects.equals(task.getCreatedById(), userId)
                || (project != null && Objects.equals(project.getOwnerId(), userId));
        if (!canDelete) {
            throw new ForbiddenException("Only task creator, project owner, or admin can delete this task");
        }
        taskCommentRepository.deleteByTaskId(taskId);
        taskRepository.delete(task);

        if (project != null) {
            activityService.log(project.getId(), taskId, userId, ActivityLog.Action.TASK_DELETED,
                    "Deleted task \"" + task.getTitle() + "\"", Map.of());
        }
    }

    public TaskDto.TaskResponse toResponse(Task task) {
        return toResponses(List.of(task)).get(0);
    }

    public List<TaskDto.TaskResponse> toResponses(List<Task> tasks) {
        if (tasks.isEmpty()) return Collections.emptyList();

        Set<String> projectIds = new HashSet<>();
        Set<String> userIds = new HashSet<>();
        List<String> taskIds = new ArrayList<>(tasks.size());

        for (Task t : tasks) {
            taskIds.add(t.getId());
            if (t.getProjectId() != null) projectIds.add(t.getProjectId());
            if (t.getAssigneeId() != null) userIds.add(t.getAssigneeId());
            if (t.getCreatedById() != null) userIds.add(t.getCreatedById());
        }

        Map<String, Project> projectsById = projectRepository.findAllById(projectIds).stream()
                .collect(Collectors.toMap(Project::getId, Function.identity()));
        Map<String, User> usersById = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        Map<String, Long> commentCounts = new HashMap<>();
        for (TaskComment comment : taskCommentRepository.findByTaskIdIn(taskIds)) {
            commentCounts.merge(comment.getTaskId(), 1L, Long::sum);
        }

        LocalDate today = LocalDate.now();

        return tasks.stream().map(task -> {
            TaskDto.TaskResponse res = new TaskDto.TaskResponse();
            res.setId(task.getId());
            res.setTitle(task.getTitle());
            res.setDescription(task.getDescription());
            res.setProjectId(task.getProjectId());
            res.setAssigneeId(task.getAssigneeId());
            res.setCreatedById(task.getCreatedById());
            res.setPriority(task.getPriority() != null ? task.getPriority().name() : Task.Priority.MEDIUM.name());
            res.setStatus(task.getStatus() != null ? task.getStatus().name() : Task.Status.TODO.name());
            res.setDueDate(task.getDueDate());
            res.setTags(task.getTags());
            res.setEstimatedHours(task.getEstimatedHours());
            res.setLoggedHours(task.getLoggedHours());
            res.setCompletedAt(task.getCompletedAt());
            res.setCreatedAt(task.getCreatedAt());
            res.setUpdatedAt(task.getUpdatedAt());

            List<Task.Subtask> subtasks = task.getSubtasks() != null ? task.getSubtasks() : Collections.emptyList();
            res.setSubtasks(subtasks);
            res.setTotalSubtasks(subtasks.size());
            res.setCompletedSubtasks((int) subtasks.stream().filter(Task.Subtask::isCompleted).count());
            res.setCommentCount(commentCounts.getOrDefault(task.getId(), 0L));

            Project project = projectsById.get(task.getProjectId());
            if (project != null) {
                res.setProjectName(project.getName());
            }

            if (task.getAssigneeId() != null) {
                User assignee = usersById.get(task.getAssigneeId());
                if (assignee != null) {
                    res.setAssigneeName(assignee.getName());
                    res.setAssigneeAvatarColor(assignee.getAvatarColor());
                }
            }

            if (task.getCreatedById() != null) {
                User creator = usersById.get(task.getCreatedById());
                if (creator != null) {
                    res.setCreatedByName(creator.getName());
                }
            }

            if (task.getDueDate() != null && task.getStatus() != Task.Status.DONE) {
                res.setOverdue(task.getDueDate().isBefore(today));
            }
            return res;
        }).collect(Collectors.toList());
    }

    private Task findTaskOrThrow(String taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
    }

    private Project verifyTaskProjectMember(Task task, String userId, boolean isAdmin) {
        Project project = projectRepository.findById(task.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!isAdmin && !project.hasMemberOrOwner(userId)) {
            throw new ForbiddenException("Access denied");
        }
        return project;
    }

    private String validateAssignee(String assigneeId, Project project) {
        if (assigneeId == null || assigneeId.isBlank()) {
            return null;
        }
        String trimmed = assigneeId.trim();
        User assignee = userRepository.findById(trimmed)
                .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found"));
        if (!assignee.isActive()) {
            throw new BadRequestException("Cannot assign task to a deactivated user");
        }
        if (!project.hasMemberOrOwner(trimmed)) {
            throw new BadRequestException("Assignee must be a member of the project");
        }
        return trimmed;
    }

    private Task.Priority parsePriority(String value) {
        try {
            return Task.Priority.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid priority. Allowed: LOW, MEDIUM, HIGH, URGENT");
        }
    }

    private Task.Status parseStatus(String value) {
        try {
            return Task.Status.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid status. Allowed: TODO, IN_PROGRESS, IN_REVIEW, DONE");
        }
    }

    private List<String> sanitizeTags(List<String> tags) {
        return tags.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .limit(15)
                .collect(Collectors.toList());
    }
}
