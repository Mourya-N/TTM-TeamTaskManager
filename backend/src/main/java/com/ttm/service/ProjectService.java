package com.ttm.service;

import com.ttm.dto.ProjectDto;
import com.ttm.dto.UserResponse;
import com.ttm.exception.BadRequestException;
import com.ttm.exception.ForbiddenException;
import com.ttm.exception.ResourceNotFoundException;
import com.ttm.model.ActivityLog;
import com.ttm.model.Project;
import com.ttm.model.Task;
import com.ttm.model.User;
import com.ttm.repository.ActivityLogRepository;
import com.ttm.repository.ProjectRepository;
import com.ttm.repository.TaskCommentRepository;
import com.ttm.repository.TaskRepository;
import com.ttm.repository.UserRepository;
import org.springframework.stereotype.Service;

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
import java.util.stream.Collectors;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final ActivityLogRepository activityLogRepository;
    private final ActivityService activityService;

    public ProjectService(ProjectRepository projectRepository,
                          UserRepository userRepository,
                          TaskRepository taskRepository,
                          TaskCommentRepository taskCommentRepository,
                          ActivityLogRepository activityLogRepository,
                          ActivityService activityService) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.taskCommentRepository = taskCommentRepository;
        this.activityLogRepository = activityLogRepository;
        this.activityService = activityService;
    }

    public ProjectDto.ProjectResponse createProject(String ownerId, ProjectDto.CreateRequest request) {
        Project project = new Project();
        project.setName(request.getName().trim());
        project.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        project.setOwnerId(ownerId);
        project.setMemberIds(new ArrayList<>(List.of(ownerId)));
        if (request.getTags() != null) {
            project.setTags(sanitizeTags(request.getTags()));
        }
        project.setDeadline(request.getDeadline());

        Project saved = projectRepository.save(project);
        activityService.log(saved.getId(), null, ownerId, ActivityLog.Action.PROJECT_CREATED,
                "Created project \"" + saved.getName() + "\"", Map.of("projectName", saved.getName()));
        return toResponse(saved);
    }

    public List<ProjectDto.ProjectResponse> getUserProjects(String userId, boolean isAdmin) {
        List<Project> projects = isAdmin
                ? projectRepository.findAll()
                : projectRepository.findByOwnerIdOrMemberIdsContaining(userId, userId);
        return toResponses(projects);
    }

    public ProjectDto.ProjectResponse getProject(String projectId, String userId, boolean isAdmin) {
        Project project = findProjectOrThrow(projectId);
        if (!isAdmin && !project.hasMemberOrOwner(userId)) {
            throw new ForbiddenException("Access denied");
        }
        return toResponse(project);
    }

    public ProjectDto.ProjectResponse updateProject(String projectId, String userId, boolean isAdmin,
                                                     ProjectDto.UpdateRequest request) {
        Project project = findProjectOrThrow(projectId);
        if (!isAdmin && !project.getOwnerId().equals(userId)) {
            throw new ForbiddenException("Only project owner or admin can update this project");
        }
        if (request.getName() != null && !request.getName().isBlank()) {
            project.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            project.setDescription(request.getDescription().trim());
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            try {
                project.setStatus(Project.Status.valueOf(request.getStatus().trim().toUpperCase()));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Invalid project status: " + request.getStatus());
            }
        }
        if (request.getTags() != null) {
            project.setTags(sanitizeTags(request.getTags()));
        }
        if (request.getDeadline() != null) {
            project.setDeadline(request.getDeadline());
        }
        project.setUpdatedAt(LocalDateTime.now());
        Project saved = projectRepository.save(project);

        activityService.log(saved.getId(), null, userId, ActivityLog.Action.PROJECT_UPDATED,
                "Updated project \"" + saved.getName() + "\"", Map.of("status", saved.getStatus().name()));
        return toResponse(saved);
    }

    public ProjectDto.ProjectResponse addMember(String projectId, String userId, boolean isAdmin,
                                                  ProjectDto.AddMemberRequest request) {
        Project project = findProjectOrThrow(projectId);
        if (!isAdmin && !project.getOwnerId().equals(userId)) {
            throw new ForbiddenException("Only project owner or admin can add members");
        }
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        User member = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + normalizedEmail));

        if (!member.isActive()) {
            throw new BadRequestException("Cannot add a deactivated user to a project");
        }

        if (project.getMemberIds() == null) {
            project.setMemberIds(new ArrayList<>());
        }
        if (!project.getMemberIds().contains(member.getId())) {
            project.getMemberIds().add(member.getId());
            project.setUpdatedAt(LocalDateTime.now());
            project = projectRepository.save(project);

            activityService.log(project.getId(), null, userId, ActivityLog.Action.MEMBER_ADDED,
                    "Added " + member.getName() + " to project",
                    Map.of("memberId", member.getId(), "memberEmail", member.getEmail()));
        }
        return toResponse(project);
    }

    public ProjectDto.ProjectResponse removeMember(String projectId, String memberId,
                                                     String userId, boolean isAdmin) {
        Project project = findProjectOrThrow(projectId);
        if (!isAdmin && !project.getOwnerId().equals(userId)) {
            throw new ForbiddenException("Only project owner or admin can remove members");
        }
        if (project.getOwnerId().equals(memberId)) {
            throw new BadRequestException("Cannot remove project owner");
        }

        if (project.getMemberIds() != null && project.getMemberIds().remove(memberId)) {
            project.setUpdatedAt(LocalDateTime.now());
            project = projectRepository.save(project);

            // Unassign any tasks in this project that were assigned to the removed member
            List<Task> assignedTasks = taskRepository.findByProjectIdAndAssigneeId(projectId, memberId);
            if (!assignedTasks.isEmpty()) {
                LocalDateTime now = LocalDateTime.now();
                for (Task t : assignedTasks) {
                    t.setAssigneeId(null);
                    t.setUpdatedAt(now);
                }
                taskRepository.saveAll(assignedTasks);
            }

            activityService.log(project.getId(), null, userId, ActivityLog.Action.MEMBER_REMOVED,
                    "Removed a member from project", Map.of("memberId", memberId));
        }
        return toResponse(project);
    }

    public void deleteProject(String projectId, String userId, boolean isAdmin) {
        Project project = findProjectOrThrow(projectId);
        if (!isAdmin && !project.getOwnerId().equals(userId)) {
            throw new ForbiddenException("Only project owner or admin can delete this project");
        }
        taskCommentRepository.deleteByProjectId(projectId);
        taskRepository.deleteByProjectId(projectId);
        activityLogRepository.deleteByProjectId(projectId);
        projectRepository.delete(project);
    }

    private Project findProjectOrThrow(String projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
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

    public ProjectDto.ProjectResponse toResponse(Project project) {
        return toResponses(List.of(project)).get(0);
    }

    public List<ProjectDto.ProjectResponse> toResponses(List<Project> projects) {
        if (projects.isEmpty()) return Collections.emptyList();

        Set<String> userIds = new HashSet<>();
        List<String> projectIds = new ArrayList<>(projects.size());
        for (Project p : projects) {
            projectIds.add(p.getId());
            if (p.getOwnerId() != null) userIds.add(p.getOwnerId());
            if (p.getMemberIds() != null) userIds.addAll(p.getMemberIds());
        }

        Map<String, User> usersById = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        Map<String, long[]> taskCountsByProject = new HashMap<>();
        for (Task task : taskRepository.findByProjectIdIn(projectIds)) {
            long[] counts = taskCountsByProject.computeIfAbsent(task.getProjectId(), k -> new long[2]);
            counts[0]++;
            if (task.getStatus() == Task.Status.DONE) {
                counts[1]++;
            }
        }

        return projects.stream().map(project -> {
            ProjectDto.ProjectResponse res = new ProjectDto.ProjectResponse();
            res.setId(project.getId());
            res.setName(project.getName());
            res.setDescription(project.getDescription());
            res.setOwnerId(project.getOwnerId());
            res.setTags(project.getTags());
            res.setDeadline(project.getDeadline());
            res.setStatus(project.getStatus() != null ? project.getStatus().name() : Project.Status.ACTIVE.name());
            res.setCreatedAt(project.getCreatedAt());
            res.setUpdatedAt(project.getUpdatedAt());

            User owner = usersById.get(project.getOwnerId());
            if (owner != null) {
                res.setOwnerName(owner.getName());
            }

            List<UserResponse> members = project.getMemberIds() == null
                    ? Collections.emptyList()
                    : project.getMemberIds().stream()
                        .map(usersById::get)
                        .filter(Objects::nonNull)
                        .map(UserResponse::from)
                        .collect(Collectors.toList());
            res.setMembers(members);

            long[] counts = taskCountsByProject.getOrDefault(project.getId(), new long[]{0L, 0L});
            res.setTotalTasks(counts[0]);
            res.setCompletedTasks(counts[1]);
            return res;
        }).collect(Collectors.toList());
    }
}
