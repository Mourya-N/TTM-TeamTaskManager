package com.ttm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class UserDto {

    public static class UpdateProfileRequest {
        @Size(min = 2, max = 50, message = "Name must be between 2 and 50 characters")
        private String name;

        @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "Avatar color must be a valid hex color (e.g. #6366f1)")
        private String avatarColor;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getAvatarColor() { return avatarColor; }
        public void setAvatarColor(String avatarColor) { this.avatarColor = avatarColor; }
    }

    public static class UpdateRoleRequest {
        @NotBlank(message = "Role is required")
        private String role;

        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
    }

    public static class UpdateStatusRequest {
        @NotNull(message = "Active status is required")
        private Boolean active;

        public Boolean getActive() { return active; }
        public void setActive(Boolean active) { this.active = active; }
    }
}
