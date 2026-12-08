package com.ttm.service;

import com.ttm.dto.ActivityDto;
import com.ttm.exception.ForbiddenException;
import com.ttm.exception.ResourceNotFoundException;
import com.ttm.model.ActivityLog;
import com.ttm.model.Project;
import com.ttm.model.User;
import com.ttm.repository.ActivityLogRepository;
import com.ttm.repository.ProjectRepository;
import com.ttm.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ActivityService {

    private final ActivityLogRepository activityLogRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;

    public ActivityService(ActivityLogRepository activityLogRepository,
                           ProjectRepository projectRepository,
                           UserRepository userRepository) {
        this.activityLogRepository = activityLogRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
    }

    public void log(String projectId, String taskId, String actorId,
                    ActivityLog.Action action, String summary, Map<String, Object> metadata) {
        ActivityLog entry = new ActivityLog();
        entry.setProjectId(projectId);
        entry.setTaskId(taskId);
        entry.setActorId(actorId);
        entry.setAction(action);
        entry.setSummary(summary);
        entry.setMetadata(metadata);
        activityLogRepository.save(entry);
    }

    public List<ActivityDto.ActivityResponse> getProjectActivities(String projectId, String userId,
                                                                   boolean isAdmin, int limit) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        if (!isAdmin && !project.hasMemberOrOwner(userId)) {
            throw new ForbiddenException("Access denied");
        }
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        List<ActivityLog> logs = activityLogRepository.findByProjectIdOrderByCreatedAtDesc(
                projectId, PageRequest.of(0, safeLimit));
        return toResponses(logs);
    }

    public List<ActivityDto.ActivityResponse> getMyActivities(String userId, boolean isAdmin, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        List<ActivityLog> logs;
        if (isAdmin) {
            logs = activityLogRepository.findAll(PageRequest.of(0, safeLimit,
                    org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt")))
                    .getContent();
        } else {
            List<String> projectIds = projectRepository.findByOwnerIdOrMemberIdsContaining(userId, userId)
                    .stream().map(Project::getId).toList();
            if (projectIds.isEmpty()) {
                logs = activityLogRepository.findByActorIdOrderByCreatedAtDesc(userId, PageRequest.of(0, safeLimit));
            } else {
                logs = activityLogRepository.findByProjectIdInOrderByCreatedAtDesc(
                        projectIds, PageRequest.of(0, safeLimit));
            }
        }
        return toResponses(logs);
    }

    public List<ActivityDto.ActivityResponse> toResponses(List<ActivityLog> logs) {
        if (logs.isEmpty()) return Collections.emptyList();

        Set<String> actorIds = logs.stream()
                .map(ActivityLog::getActorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<String, User> usersById = userRepository.findAllById(actorIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        return logs.stream().map(entry -> {
            ActivityDto.ActivityResponse dto = new ActivityDto.ActivityResponse();
            dto.setId(entry.getId());
            dto.setProjectId(entry.getProjectId());
            dto.setTaskId(entry.getTaskId());
            dto.setActorId(entry.getActorId());
            dto.setAction(entry.getAction() != null ? entry.getAction().name() : null);
            dto.setSummary(entry.getSummary());
            dto.setMetadata(entry.getMetadata());
            dto.setCreatedAt(entry.getCreatedAt());

            User actor = usersById.get(entry.getActorId());
            if (actor != null) {
                dto.setActorName(actor.getName());
                dto.setActorAvatarColor(actor.getAvatarColor());
            }
            return dto;
        }).collect(Collectors.toList());
    }
}
