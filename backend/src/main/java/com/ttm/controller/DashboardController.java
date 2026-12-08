package com.ttm.controller;

import com.ttm.dto.ActivityDto;
import com.ttm.security.SecurityUtils;
import com.ttm.security.UserPrincipal;
import com.ttm.service.ActivityService;
import com.ttm.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final DashboardService dashboardService;
    private final ActivityService activityService;

    public DashboardController(DashboardService dashboardService, ActivityService activityService) {
        this.dashboardService = dashboardService;
        this.activityService = activityService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardService.DashboardStats> getDashboard() {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(dashboardService.getDashboardStats(principal.getId(), principal.isAdmin()));
    }

    @GetMapping("/activities/my")
    public ResponseEntity<List<ActivityDto.ActivityResponse>> getMyActivities(
            @RequestParam(defaultValue = "25") int limit) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(activityService.getMyActivities(principal.getId(), principal.isAdmin(), limit));
    }
}
