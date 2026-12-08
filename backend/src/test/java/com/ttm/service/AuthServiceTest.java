package com.ttm.service;

import com.ttm.dto.AuthDto;
import com.ttm.exception.AccountLockedException;
import com.ttm.exception.BadRequestException;
import com.ttm.exception.ConflictException;
import com.ttm.exception.ForbiddenException;
import com.ttm.exception.UnauthorizedException;
import com.ttm.model.ActivityLog;
import com.ttm.model.RefreshToken;
import com.ttm.model.User;
import com.ttm.repository.RefreshTokenRepository;
import com.ttm.repository.UserRepository;
import com.ttm.security.GoogleTokenVerifier;
import com.ttm.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private GoogleTokenVerifier googleTokenVerifier;
    @Mock private ActivityService activityService;

    private PasswordEncoder passwordEncoder;
    private JwtUtils jwtUtils;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "jwtSecret", "TestSecretKey_MustBeAtLeast32BytesLongForHS256!");
        ReflectionTestUtils.setField(jwtUtils, "jwtExpiration", 3600000L);
        ReflectionTestUtils.setField(jwtUtils, "refreshExpiration", 604800000L);

        authService = new AuthService(userRepository, refreshTokenRepository, passwordEncoder,
                jwtUtils, googleTokenVerifier, activityService);
        ReflectionTestUtils.setField(authService, "maxFailedAttempts", 5);
        ReflectionTestUtils.setField(authService, "lockDurationMinutes", 15L);
        ReflectionTestUtils.setField(authService, "adminInviteCode", "SECRET-ADMIN-2026");
    }

    @Test
    void signup_firstUserBecomesAdmin_secondUserCannotSelfElevateToAdmin() {
        AuthDto.SignupRequest firstReq = new AuthDto.SignupRequest();
        firstReq.setName("First User");
        firstReq.setEmail("First@Example.com");
        firstReq.setPassword("Password123");
        firstReq.setRole("MEMBER");

        when(userRepository.existsByEmail("first@example.com")).thenReturn(false);
        when(userRepository.count()).thenReturn(0L);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("u1");
            return u;
        });
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthDto.AuthResponse firstRes = authService.signup(firstReq, "127.0.0.1", "JUnit");
        assertEquals("ADMIN", firstRes.getUser().getRole());
        assertEquals("first@example.com", firstRes.getUser().getEmail());
        assertNotNull(firstRes.getToken());
        assertNotNull(firstRes.getRefreshToken());

        // Second user explicitly requests ADMIN without valid invite code -> forced to MEMBER
        AuthDto.SignupRequest secondReq = new AuthDto.SignupRequest();
        secondReq.setName("Attacker");
        secondReq.setEmail("attacker@example.com");
        secondReq.setPassword("Password123");
        secondReq.setRole("ADMIN");

        when(userRepository.existsByEmail("attacker@example.com")).thenReturn(false);
        when(userRepository.count()).thenReturn(1L);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("u2");
            return u;
        });

        AuthDto.AuthResponse secondRes = authService.signup(secondReq, "127.0.0.1", "JUnit");
        assertEquals("MEMBER", secondRes.getUser().getRole());
    }

    @Test
    void signup_withValidAdminInviteCode_grantsAdminRole() {
        AuthDto.SignupRequest req = new AuthDto.SignupRequest();
        req.setName("Invited Admin");
        req.setEmail("admin2@example.com");
        req.setPassword("Password123");
        req.setAdminInviteCode("SECRET-ADMIN-2026");

        when(userRepository.existsByEmail("admin2@example.com")).thenReturn(false);
        when(userRepository.count()).thenReturn(5L);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("u3");
            return u;
        });

        AuthDto.AuthResponse res = authService.signup(req, "127.0.0.1", "JUnit");
        assertEquals("ADMIN", res.getUser().getRole());
    }

    @Test
    void signup_duplicateEmail_throwsConflict() {
        AuthDto.SignupRequest req = new AuthDto.SignupRequest();
        req.setName("Dup");
        req.setEmail("dup@example.com");
        req.setPassword("Password123");

        when(userRepository.existsByEmail("dup@example.com")).thenReturn(true);
        assertThrows(ConflictException.class, () -> authService.signup(req, "127.0.0.1", "JUnit"));
    }

    @Test
    void login_fiveFailedAttempts_locksAccount() {
        User user = new User();
        user.setId("u1");
        user.setName("Alice");
        user.setEmail("alice@example.com");
        user.setPassword(passwordEncoder.encode("CorrectPass1"));
        user.setActive(true);

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthDto.LoginRequest badReq = new AuthDto.LoginRequest();
        badReq.setEmail("alice@example.com");
        badReq.setPassword("WrongPass1");

        for (int i = 0; i < 5; i++) {
            assertThrows(UnauthorizedException.class, () -> authService.login(badReq, "127.0.0.1", "JUnit"));
        }
        assertTrue(user.isLocked());

        // Even with the right password, account stays locked
        AuthDto.LoginRequest goodReq = new AuthDto.LoginRequest();
        goodReq.setEmail("alice@example.com");
        goodReq.setPassword("CorrectPass1");
        assertThrows(AccountLockedException.class, () -> authService.login(goodReq, "127.0.0.1", "JUnit"));
    }

    @Test
    void login_deactivatedAccount_throwsForbidden() {
        User user = new User();
        user.setId("u1");
        user.setEmail("inactive@example.com");
        user.setPassword(passwordEncoder.encode("CorrectPass1"));
        user.setActive(false);

        when(userRepository.findByEmail("inactive@example.com")).thenReturn(Optional.of(user));

        AuthDto.LoginRequest req = new AuthDto.LoginRequest();
        req.setEmail("inactive@example.com");
        req.setPassword("CorrectPass1");

        assertThrows(ForbiddenException.class, () -> authService.login(req, "127.0.0.1", "JUnit"));
    }

    @Test
    void refresh_reusedRevokedToken_revokesAllUserTokens() {
        RefreshToken revokedToken = new RefreshToken();
        revokedToken.setId("rt1");
        revokedToken.setUserId("u1");
        revokedToken.setTokenHash(jwtUtils.hashToken("old-raw-token"));
        revokedToken.setRevoked(true);
        revokedToken.setExpiresAt(Instant.now().plusSeconds(3600));

        RefreshToken activeToken = new RefreshToken();
        activeToken.setId("rt2");
        activeToken.setUserId("u1");
        activeToken.setRevoked(false);
        activeToken.setExpiresAt(Instant.now().plusSeconds(3600));

        when(refreshTokenRepository.findByTokenHash(jwtUtils.hashToken("old-raw-token")))
                .thenReturn(Optional.of(revokedToken));
        when(refreshTokenRepository.findByUserIdAndRevokedFalse("u1"))
                .thenReturn(List.of(activeToken));

        AuthDto.RefreshTokenRequest req = new AuthDto.RefreshTokenRequest();
        req.setRefreshToken("old-raw-token");

        assertThrows(UnauthorizedException.class, () -> authService.refresh(req, "127.0.0.1", "JUnit"));
        assertTrue(activeToken.isRevoked());
        verify(refreshTokenRepository).saveAll(List.of(activeToken));
    }

    @Test
    void changePassword_incrementsTokenVersionAndRevokesTokens() {
        User user = new User();
        user.setId("u1");
        user.setName("Alice");
        user.setEmail("alice@example.com");
        user.setPassword(passwordEncoder.encode("OldPass123"));
        user.setRole(User.Role.MEMBER);
        user.setTokenVersion(2);

        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(refreshTokenRepository.findByUserIdAndRevokedFalse("u1")).thenReturn(List.of());

        AuthDto.ChangePasswordRequest sameReq = new AuthDto.ChangePasswordRequest();
        sameReq.setCurrentPassword("OldPass123");
        sameReq.setNewPassword("OldPass123");
        assertThrows(BadRequestException.class, () -> authService.changePassword("u1", sameReq, "127.0.0.1", "JUnit"));

        AuthDto.ChangePasswordRequest validReq = new AuthDto.ChangePasswordRequest();
        validReq.setCurrentPassword("OldPass123");
        validReq.setNewPassword("NewPass456");

        AuthDto.AuthResponse res = authService.changePassword("u1", validReq, "127.0.0.1", "JUnit");
        assertEquals(3, user.getTokenVersion());
        assertTrue(passwordEncoder.matches("NewPass456", user.getPassword()));
        assertEquals(3, jwtUtils.extractTokenVersion(res.getToken()));

        ArgumentCaptor<ActivityLog.Action> actionCaptor = ArgumentCaptor.forClass(ActivityLog.Action.class);
        verify(activityService).log(isNull(), isNull(), eq("u1"), actionCaptor.capture(), anyString(), anyMap());
        assertEquals(ActivityLog.Action.PASSWORD_CHANGED, actionCaptor.getValue());
    }

    @Test
    void googleAuth_newUserSignup_createsGoogleUserWithMemberRoleAfterFirstUser() {
        GoogleTokenVerifier.GoogleUserInfo googleInfo = new GoogleTokenVerifier.GoogleUserInfo(
                "google-sub-123", "guser@example.com", true, "Google User", "https://example.com/pic.png");
        when(googleTokenVerifier.verify("valid-id-token")).thenReturn(googleInfo);
        when(userRepository.findByGoogleId("google-sub-123")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("guser@example.com")).thenReturn(Optional.empty());
        when(userRepository.count()).thenReturn(2L);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("ug1");
            return u;
        });
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthDto.GoogleAuthRequest req = new AuthDto.GoogleAuthRequest();
        req.setIdToken("valid-id-token");

        AuthDto.AuthResponse res = authService.authenticateWithGoogle(req, "127.0.0.1", "JUnit");
        assertEquals("MEMBER", res.getUser().getRole());
        assertEquals("GOOGLE", res.getUser().getAuthProvider());
        assertEquals("https://example.com/pic.png", res.getUser().getAvatarUrl());
        assertNotNull(res.getToken());
        assertNotNull(res.getRefreshToken());
    }

    @Test
    void googleAuth_existingLocalUser_linksGoogleAccountSafely() {
        User existing = new User();
        existing.setId("u1");
        existing.setName("Local User");
        existing.setEmail("local@example.com");
        existing.setPassword("hashed");
        existing.setAuthProvider(User.AuthProvider.LOCAL);
        existing.setRole(User.Role.MEMBER);
        existing.setActive(true);

        GoogleTokenVerifier.GoogleUserInfo googleInfo = new GoogleTokenVerifier.GoogleUserInfo(
                "google-sub-999", "local@example.com", true, "Local User", null);
        when(googleTokenVerifier.verify("valid-id-token")).thenReturn(googleInfo);
        when(userRepository.findByGoogleId("google-sub-999")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("local@example.com")).thenReturn(Optional.of(existing));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthDto.GoogleAuthRequest req = new AuthDto.GoogleAuthRequest();
        req.setIdToken("valid-id-token");

        AuthDto.AuthResponse res = authService.authenticateWithGoogle(req, "127.0.0.1", "JUnit");
        assertEquals("google-sub-999", existing.getGoogleId());
        assertEquals(User.AuthProvider.LOCAL_AND_GOOGLE, existing.getAuthProvider());
        assertEquals("LOCAL_AND_GOOGLE", res.getUser().getAuthProvider());
    }

    @Test
    void login_googleOnlyUserWithoutPassword_throwsClearUnauthorized() {
        User googleOnly = new User();
        googleOnly.setId("ug1");
        googleOnly.setEmail("gonly@example.com");
        googleOnly.setPassword(null);
        googleOnly.setAuthProvider(User.AuthProvider.GOOGLE);
        googleOnly.setActive(true);

        when(userRepository.findByEmail("gonly@example.com")).thenReturn(Optional.of(googleOnly));

        AuthDto.LoginRequest req = new AuthDto.LoginRequest();
        req.setEmail("gonly@example.com");
        req.setPassword("AnyPass123");

        UnauthorizedException ex = assertThrows(
                UnauthorizedException.class,
                () -> authService.login(req, "127.0.0.1", "JUnit")
        );
        assertTrue(ex.getMessage().contains("Google Sign-In"));
    }
}
