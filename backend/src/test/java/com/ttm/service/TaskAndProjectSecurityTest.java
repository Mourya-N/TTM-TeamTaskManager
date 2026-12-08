package com.ttm.service;

import com.ttm.dto.TaskDto;
import com.ttm.exception.BadRequestException;
import com.ttm.exception.ForbiddenException;
import com.ttm.model.Project;
import com.ttm.model.Task;
import com.ttm.model.User;
import com.ttm.repository.ActivityLogRepository;
import com.ttm.repository.ProjectRepository;
import com.ttm.repository.TaskCommentRepository;
import com.ttm.repository.TaskRepository;
import com.ttm.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskAndProjectSecurityTest {

    @Mock private TaskRepository taskRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private UserRepository userRepository;
    @Mock private TaskCommentRepository taskCommentRepository;
    @Mock private ActivityLogRepository activityLogRepository;
    @Mock private MongoTemplate mongoTemplate;
    @Mock private ActivityService activityService;
    @Mock private AuthService authService;

    private TaskService taskService;
    private ProjectService projectService;
    private UserService userService;

    @BeforeEach
    void setUp() {
        taskService = new TaskService(taskRepository, projectRepository, userRepository,
                taskCommentRepository, mongoTemplate, activityService);
        projectService = new ProjectService(projectRepository, userRepository, taskRepository,
                taskCommentRepository, activityLogRepository, activityService);
        userService = new UserService(userRepository, authService, activityService);
    }

    @Test
    void getTask_nonMember_throwsForbiddenIdorPrevented() {
        Project project = new Project();
        project.setId("p1");
        project.setOwnerId("owner1");
        project.setMemberIds(List.of("owner1", "member1"));

        Task task = new Task();
        task.setId("t1");
        task.setTitle("Secret Task");
        task.setProjectId("p1");
        task.setCreatedById("owner1");

        when(taskRepository.findById("t1")).thenReturn(Optional.of(task));
        when(projectRepository.findById("p1")).thenReturn(Optional.of(project));

        assertThrows(ForbiddenException.class, () -> taskService.getTask("t1", "outsider", false));
    }

    @Test
    void createTask_assigningNonProjectMember_throwsBadRequest() {
        Project project = new Project();
        project.setId("p1");
        project.setOwnerId("owner1");
        project.setMemberIds(List.of("owner1"));

        User outsider = new User();
        outsider.setId("outsider");
        outsider.setActive(true);

        when(projectRepository.findById("p1")).thenReturn(Optional.of(project));
        when(userRepository.findById("outsider")).thenReturn(Optional.of(outsider));

        TaskDto.CreateRequest req = new TaskDto.CreateRequest();
        req.setTitle("Test Task");
        req.setProjectId("p1");
        req.setAssigneeId("outsider");

        assertThrows(BadRequestException.class, () -> taskService.createTask("owner1", false, req));
    }

    @Test
    void updateTask_doneSetsCompletedAtAndSubtasksWork() {
        Project project = new Project();
        project.setId("p1");
        project.setName("Alpha");
        project.setOwnerId("owner1");
        project.setMemberIds(List.of("owner1"));

        Task task = new Task();
        task.setId("t1");
        task.setTitle("Build API");
        task.setProjectId("p1");
        task.setCreatedById("owner1");
        task.setStatus(Task.Status.TODO);

        when(taskRepository.findById("t1")).thenReturn(Optional.of(task));
        when(projectRepository.findById("p1")).thenReturn(Optional.of(project));
        when(projectRepository.findAllById(any())).thenReturn(List.of(project));
        when(userRepository.findAllById(any())).thenReturn(List.of());
        when(taskCommentRepository.findByTaskIdIn(any())).thenReturn(List.of());
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskDto.SubtaskRequest subReq = new TaskDto.SubtaskRequest();
        subReq.setTitle("Write tests");
        TaskDto.TaskResponse withSub = taskService.addSubtask("t1", "owner1", false, subReq);
        assertEquals(1, withSub.getTotalSubtasks());
        assertEquals(0, withSub.getCompletedSubtasks());

        String subId = withSub.getSubtasks().get(0).getId();
        TaskDto.SubtaskUpdateRequest toggleReq = new TaskDto.SubtaskUpdateRequest();
        toggleReq.setCompleted(true);
        TaskDto.TaskResponse toggled = taskService.updateSubtask("t1", subId, "owner1", false, toggleReq);
        assertEquals(1, toggled.getCompletedSubtasks());

        TaskDto.UpdateRequest doneReq = new TaskDto.UpdateRequest();
        doneReq.setStatus("DONE");
        TaskDto.TaskResponse completed = taskService.updateTask("t1", "owner1", false, doneReq);
        assertEquals("DONE", completed.getStatus());
        assertNotNull(completed.getCompletedAt());
    }

    @Test
    void deleteProject_cascadesToCommentsTasksAndActivities() {
        Project project = new Project();
        project.setId("p1");
        project.setOwnerId("owner1");

        when(projectRepository.findById("p1")).thenReturn(Optional.of(project));

        projectService.deleteProject("p1", "owner1", false);

        verify(taskCommentRepository).deleteByProjectId("p1");
        verify(taskRepository).deleteByProjectId("p1");
        verify(activityLogRepository).deleteByProjectId("p1");
        verify(projectRepository).delete(project);
    }

    @Test
    void removeMember_unassignsMemberTasksInProject() {
        Project project = new Project();
        project.setId("p1");
        project.setOwnerId("owner1");
        project.setMemberIds(new ArrayList<>(List.of("owner1", "m1")));

        Task task = new Task();
        task.setId("t1");
        task.setProjectId("p1");
        task.setAssigneeId("m1");

        when(projectRepository.findById("p1")).thenReturn(Optional.of(project));
        when(projectRepository.save(any(Project.class))).thenAnswer(inv -> inv.getArgument(0));
        when(taskRepository.findByProjectIdAndAssigneeId("p1", "m1")).thenReturn(List.of(task));
        when(userRepository.findAllById(any())).thenReturn(List.of());
        when(taskRepository.findByProjectIdIn(any())).thenReturn(List.of());

        projectService.removeMember("p1", "m1", "owner1", false);

        assertNull(task.getAssigneeId());
        verify(taskRepository).saveAll(List.of(task));
    }

    @Test
    void updateUserRole_preventsDemotingLastAdmin() {
        User admin = new User();
        admin.setId("a1");
        admin.setEmail("admin@example.com");
        admin.setRole(User.Role.ADMIN);
        admin.setActive(true);

        when(userRepository.findById("a1")).thenReturn(Optional.of(admin));
        when(userRepository.countByRoleAndActiveTrue(User.Role.ADMIN)).thenReturn(1L);

        assertThrows(BadRequestException.class, () -> userService.updateUserRole("a1", "a1", "MEMBER"));
    }
}
