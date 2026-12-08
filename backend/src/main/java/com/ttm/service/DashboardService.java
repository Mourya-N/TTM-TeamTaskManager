package com.ttm.service;

import com.ttm.dto.ActivityDto;
import com.ttm.dto.TaskDto;
import com.ttm.model.Project;
import com.ttm.model.Task;
import com.ttm.repository.ProjectRepository;
import com.ttm.repository.TaskRepository;
import com.ttm.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskService taskService;
    private final ActivityService activityService;

    public DashboardService(ProjectRepository projectRepository,
                            TaskRepository taskRepository,
                            UserRepository userRepository,
                            TaskService taskService,
                            ActivityService activityService) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.taskService = taskService;
        this.activityService = activityService;
    }

    public DashboardStats getDashboardStats(String userId, boolean isAdmin) {
        DashboardStats stats = new DashboardStats();

        List<Project> projects = isAdmin
                ? projectRepository.findAll()
                : projectRepository.findByOwnerIdOrMemberIdsContaining(userId, userId);

        stats.setTotalProjects(projects.size());
        stats.setActiveProjects((int) projects.stream()
                .filter(p -> p.getStatus() == Project.Status.ACTIVE).count());

        List<String> projectIds = projects.stream().map(Project::getId).toList();
        List<Task> projectTasks = projectIds.isEmpty() ? List.of() : taskRepository.findByProjectIdIn(projectIds);

        List<Task> relevantTasks = isAdmin
                ? taskRepository.findAll()
                : taskRepository.findByAssigneeId(userId);

        LocalDate today = LocalDate.now();
        LocalDate nextWeek = today.plusDays(7);

        stats.setTotalTasks(relevantTasks.size());
        stats.setCompletedTasks((int) relevantTasks.stream()
                .filter(t -> t.getStatus() == Task.Status.DONE).count());
        stats.setInProgressTasks((int) relevantTasks.stream()
                .filter(t -> t.getStatus() == Task.Status.IN_PROGRESS).count());
        stats.setOverdueTasks((int) relevantTasks.stream()
                .filter(t -> t.getDueDate() != null && t.getDueDate().isBefore(today)
                        && t.getStatus() != Task.Status.DONE).count());

        if (isAdmin) {
            stats.setTotalMembers((int) userRepository.count());
        }

        Comparator<Task> byCreatedDesc = Comparator.comparing(
                Task::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));

        List<Task> recent = relevantTasks.stream()
                .sorted(byCreatedDesc)
                .limit(10)
                .toList();
        stats.setRecentTasks(taskService.toResponses(recent));

        List<Task> upcoming = relevantTasks.stream()
                .filter(t -> t.getDueDate() != null
                        && t.getStatus() != Task.Status.DONE
                        && !t.getDueDate().isBefore(today)
                        && !t.getDueDate().isAfter(nextWeek))
                .sorted(Comparator.comparing(Task::getDueDate))
                .limit(10)
                .toList();
        stats.setUpcomingDeadlines(taskService.toResponses(upcoming));

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (Task.Status s : Task.Status.values()) {
            byStatus.put(s.name(), relevantTasks.stream().filter(t -> t.getStatus() == s).count());
        }
        stats.setTasksByStatus(byStatus);

        Map<String, Long> byPriority = new LinkedHashMap<>();
        for (Task.Priority p : Task.Priority.values()) {
            byPriority.put(p.name(), relevantTasks.stream().filter(t -> t.getPriority() == p).count());
        }
        stats.setTasksByPriority(byPriority);

        Map<String, List<Task>> tasksByProject = projectTasks.stream()
                .collect(Collectors.groupingBy(Task::getProjectId));

        stats.setProjectProgress(projects.stream().limit(5).map(p -> {
            ProjectProgress pp = new ProjectProgress();
            pp.setProjectId(p.getId());
            pp.setProjectName(p.getName());
            List<Task> tasks = tasksByProject.getOrDefault(p.getId(), List.of());
            int total = tasks.size();
            int done = (int) tasks.stream().filter(t -> t.getStatus() == Task.Status.DONE).count();
            pp.setTotalTasks(total);
            pp.setCompletedTasks(done);
            pp.setProgress(total == 0 ? 0 : (done * 100 / total));
            return pp;
        }).collect(Collectors.toList()));

        stats.setRecentActivities(activityService.getMyActivities(userId, isAdmin, 10));

        return stats;
    }

    public static class DashboardStats {
        private int totalProjects;
        private int activeProjects;
        private int totalTasks;
        private int completedTasks;
        private int inProgressTasks;
        private int overdueTasks;
        private Integer totalMembers;
        private List<TaskDto.TaskResponse> recentTasks;
        private List<TaskDto.TaskResponse> upcomingDeadlines;
        private Map<String, Long> tasksByStatus;
        private Map<String, Long> tasksByPriority;
        private List<ProjectProgress> projectProgress;
        private List<ActivityDto.ActivityResponse> recentActivities;

        public int getTotalProjects() { return totalProjects; }
        public void setTotalProjects(int v) { this.totalProjects = v; }

        public int getActiveProjects() { return activeProjects; }
        public void setActiveProjects(int v) { this.activeProjects = v; }

        public int getTotalTasks() { return totalTasks; }
        public void setTotalTasks(int v) { this.totalTasks = v; }

        public int getCompletedTasks() { return completedTasks; }
        public void setCompletedTasks(int v) { this.completedTasks = v; }

        public int getInProgressTasks() { return inProgressTasks; }
        public void setInProgressTasks(int v) { this.inProgressTasks = v; }

        public int getOverdueTasks() { return overdueTasks; }
        public void setOverdueTasks(int v) { this.overdueTasks = v; }

        public Integer getTotalMembers() { return totalMembers; }
        public void setTotalMembers(Integer v) { this.totalMembers = v; }

        public List<TaskDto.TaskResponse> getRecentTasks() { return recentTasks; }
        public void setRecentTasks(List<TaskDto.TaskResponse> v) { this.recentTasks = v; }

        public List<TaskDto.TaskResponse> getUpcomingDeadlines() { return upcomingDeadlines; }
        public void setUpcomingDeadlines(List<TaskDto.TaskResponse> v) { this.upcomingDeadlines = v; }

        public Map<String, Long> getTasksByStatus() { return tasksByStatus; }
        public void setTasksByStatus(Map<String, Long> v) { this.tasksByStatus = v; }

        public Map<String, Long> getTasksByPriority() { return tasksByPriority; }
        public void setTasksByPriority(Map<String, Long> v) { this.tasksByPriority = v; }

        public List<ProjectProgress> getProjectProgress() { return projectProgress; }
        public void setProjectProgress(List<ProjectProgress> v) { this.projectProgress = v; }

        public List<ActivityDto.ActivityResponse> getRecentActivities() { return recentActivities; }
        public void setRecentActivities(List<ActivityDto.ActivityResponse> v) { this.recentActivities = v; }
    }

    public static class ProjectProgress {
        private String projectId;
        private String projectName;
        private int totalTasks;
        private int completedTasks;
        private int progress;

        public String getProjectId() { return projectId; }
        public void setProjectId(String v) { this.projectId = v; }

        public String getProjectName() { return projectName; }
        public void setProjectName(String v) { this.projectName = v; }

        public int getTotalTasks() { return totalTasks; }
        public void setTotalTasks(int v) { this.totalTasks = v; }

        public int getCompletedTasks() { return completedTasks; }
        public void setCompletedTasks(int v) { this.completedTasks = v; }

        public int getProgress() { return progress; }
        public void setProgress(int v) { this.progress = v; }
    }
}
