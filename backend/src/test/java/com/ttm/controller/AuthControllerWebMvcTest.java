package com.ttm.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ttm.config.SecurityConfig;
import com.ttm.dto.AuthDto;
import com.ttm.exception.GlobalExceptionHandler;
import com.ttm.model.User;
import com.ttm.repository.UserRepository;
import com.ttm.security.GoogleTokenVerifier;
import com.ttm.security.JwtAuthFilter;
import com.ttm.security.JwtUtils;
import com.ttm.security.RateLimitFilter;
import com.ttm.service.AuthService;
import com.ttm.service.ProjectService;
import com.ttm.service.ActivityService;
import com.ttm.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {AuthController.class, UserController.class, ProjectController.class})
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtUtils.class, RateLimitFilter.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.jwt.secret=WebMvcTestSecretKey_MustBeAtLeast32BytesLong!",
        "app.jwt.expiration=3600000",
        "app.jwt.refresh-expiration=604800000",
        "app.security.rate-limit.enabled=true",
        "app.security.rate-limit.max-requests=3",
        "app.security.rate-limit.window-seconds=60"
})
class AuthControllerWebMvcTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JwtUtils jwtUtils;

    @MockBean private AuthService authService;
    @MockBean private GoogleTokenVerifier googleTokenVerifier;
    @MockBean private UserService userService;
    @MockBean private ProjectService projectService;
    @MockBean private ActivityService activityService;
    @MockBean private UserRepository userRepository;

    @Test
    void unauthenticatedRequestToProtectedEndpoint_returns401Json() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void memberAccessingAdminUsersEndpoint_returns403Json() throws Exception {
        User member = new User();
        member.setId("m1");
        member.setName("Member");
        member.setEmail("member@example.com");
        member.setPassword("encoded");
        member.setRole(User.Role.MEMBER);
        member.setActive(true);
        member.setTokenVersion(0);

        when(userRepository.findByEmail("member@example.com")).thenReturn(Optional.of(member));

        String token = jwtUtils.generateToken(member.getEmail(), member.getId(), "MEMBER", 0);

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void tokenWithStaleVersion_returns401() throws Exception {
        User user = new User();
        user.setId("u1");
        user.setEmail("alice@example.com");
        user.setPassword("encoded");
        user.setRole(User.Role.MEMBER);
        user.setActive(true);
        user.setTokenVersion(2);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));

        String staleToken = jwtUtils.generateToken("alice@example.com", "u1", "MEMBER", 1);

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + staleToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void signup_weakPassword_returns400WithFieldErrors() throws Exception {
        AuthDto.SignupRequest req = new AuthDto.SignupRequest();
        req.setName("Alice");
        req.setEmail("alice@example.com");
        req.setPassword("weak");

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void login_exceedingRateLimit_returns429() throws Exception {
        AuthDto.LoginRequest req = new AuthDto.LoginRequest();
        req.setEmail("ratelimit@example.com");
        req.setPassword("Password123");

        String body = objectMapper.writeValueAsString(req);

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .header("X-Forwarded-For", "203.0.113.50")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", "203.0.113.50")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }

    @Test
    void providersEndpoint_isPublicAndReturnsGoogleStatus() throws Exception {
        when(googleTokenVerifier.isConfigured()).thenReturn(true);
        when(googleTokenVerifier.getClientId()).thenReturn("test-client-id.apps.googleusercontent.com");

        mockMvc.perform(get("/api/auth/providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.googleEnabled").value(true))
                .andExpect(jsonPath("$.googleClientId").value("test-client-id.apps.googleusercontent.com"));
    }

    @Test
    void googleAuth_missingIdToken_returns400ValidationError() throws Exception {
        mockMvc.perform(post("/api/auth/google")
                        .header("X-Forwarded-For", "203.0.113.51")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.idToken").exists());
    }
}
