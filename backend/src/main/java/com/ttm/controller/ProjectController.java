package com.ttm.controller;

import com.ttm.dto.ActivityDto;
import com.ttm.dto.ProjectDto;
import com.ttm.security.SecurityUtils;
import com.ttm.security.UserPrincipal;
import com.ttm.service.ActivityService;
import com.ttm.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final ActivityService activityService;

    public ProjectController(ProjectService projectService, ActivityService activityService) {
        this.projectService = projectService;
        this.activityService = activityService;
    }

    @PostMapping
    public ResponseEntity<ProjectDto.ProjectResponse> createProject(
            @Valid @RequestBody ProjectDto.CreateRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectService.createProject(principal.getId(), request));
    }

    @GetMapping
    public ResponseEntity<List<ProjectDto.ProjectResponse>> getProjects() {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(projectService.getUserProjects(principal.getId(), principal.isAdmin()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProjectDto.ProjectResponse> getProject(@PathVariable String id) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(projectService.getProject(id, principal.getId(), principal.isAdmin()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProjectDto.ProjectResponse> updateProject(
            @PathVariable String id,
            @Valid @RequestBody ProjectDto.UpdateRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(projectService.updateProject(id, principal.getId(), principal.isAdmin(), request));
    }

    @PostMapping("/{id}/members")
    public ResponseEntity<ProjectDto.ProjectResponse> addMember(
            @PathVariable String id,
            @Valid @RequestBody ProjectDto.AddMemberRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(projectService.addMember(id, principal.getId(), principal.isAdmin(), request));
    }

    @DeleteMapping("/{id}/members/{memberId}")
    public ResponseEntity<ProjectDto.ProjectResponse> removeMember(
            @PathVariable String id,
            @PathVariable String memberId) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(projectService.removeMember(id, memberId, principal.getId(), principal.isAdmin()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteProject(@PathVariable String id) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        projectService.deleteProject(id, principal.getId(), principal.isAdmin());
        return ResponseEntity.ok(Map.of("message", "Project deleted successfully"));
    }

    @GetMapping("/{id}/activities")
    public ResponseEntity<List<ActivityDto.ActivityResponse>> getProjectActivities(
            @PathVariable String id,
            @RequestParam(defaultValue = "25") int limit) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(
                activityService.getProjectActivities(id, principal.getId(), principal.isAdmin(), limit));
    }
}
