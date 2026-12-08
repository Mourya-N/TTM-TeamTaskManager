package com.ttm.service;

import com.ttm.dto.UserDto;
import com.ttm.dto.UserResponse;
import com.ttm.exception.BadRequestException;
import com.ttm.exception.ResourceNotFoundException;
import com.ttm.model.ActivityLog;
import com.ttm.model.User;
import com.ttm.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final AuthService authService;
    private final ActivityService activityService;

    public UserService(UserRepository userRepository, AuthService authService, ActivityService activityService) {
        this.userRepository = userRepository;
        this.authService = authService;
        this.activityService = activityService;
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(UserResponse::from)
                .collect(Collectors.toList());
    }

    public List<UserResponse> searchActiveUsers(String query) {
        if (query == null || query.trim().length() < 2) {
            return List.of();
        }
        String safeRegex = Pattern.quote(query.trim());
        return userRepository.searchActiveUsers(safeRegex).stream()
                .limit(20)
                .map(UserResponse::from)
                .collect(Collectors.toList());
    }

    public UserResponse getUserById(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return UserResponse.from(user);
    }

    public UserResponse updateProfile(String userId, UserDto.UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName().trim());
        }
        if (request.getAvatarColor() != null && !request.getAvatarColor().isBlank()) {
            user.setAvatarColor(request.getAvatarColor().trim());
        }
        user.setUpdatedAt(LocalDateTime.now());
        return UserResponse.from(userRepository.save(user));
    }

    public UserResponse updateUserRole(String targetUserId, String actorId, String rawRole) {
        if (rawRole == null || rawRole.isBlank()) {
            throw new BadRequestException("Role is required");
        }
        User.Role newRole;
        try {
            newRole = User.Role.valueOf(rawRole.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid role. Allowed values: ADMIN, MEMBER");
        }

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getRole() == User.Role.ADMIN && newRole != User.Role.ADMIN
                && userRepository.countByRoleAndActiveTrue(User.Role.ADMIN) <= 1) {
            throw new BadRequestException("Cannot demote the last active administrator");
        }

        if (user.getRole() != newRole) {
            User.Role previousRole = user.getRole();
            user.setRole(newRole);
            user.incrementTokenVersion();
            user.setUpdatedAt(LocalDateTime.now());
            user = userRepository.save(user);

            activityService.log(null, null, actorId, ActivityLog.Action.USER_ROLE_CHANGED,
                    "Changed role of " + user.getEmail() + " from " + previousRole + " to " + newRole,
                    Map.of("targetUserId", targetUserId, "role", newRole.name()));
        }

        return UserResponse.from(user);
    }

    public UserResponse updateUserStatus(String targetUserId, String actorId, boolean active) {
        if (targetUserId.equals(actorId) && !active) {
            throw new BadRequestException("You cannot deactivate your own account");
        }

        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!active && user.getRole() == User.Role.ADMIN && user.isActive()
                && userRepository.countByRoleAndActiveTrue(User.Role.ADMIN) <= 1) {
            throw new BadRequestException("Cannot deactivate the last active administrator");
        }

        user.setActive(active);
        if (!active) {
            user.incrementTokenVersion();
            authService.revokeAllRefreshTokens(targetUserId);
        } else {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
        }
        user.setUpdatedAt(LocalDateTime.now());
        User saved = userRepository.save(user);

        activityService.log(null, null, actorId, ActivityLog.Action.USER_STATUS_CHANGED,
                (active ? "Activated " : "Deactivated ") + "account " + saved.getEmail(),
                Map.of("targetUserId", targetUserId, "active", active));

        return UserResponse.from(saved);
    }
}
