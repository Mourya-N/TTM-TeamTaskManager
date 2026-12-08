package com.ttm.service;

import com.ttm.dto.AuthDto;
import com.ttm.dto.UserResponse;
import com.ttm.exception.AccountLockedException;
import com.ttm.exception.BadRequestException;
import com.ttm.exception.ConflictException;
import com.ttm.exception.ForbiddenException;
import com.ttm.exception.ResourceNotFoundException;
import com.ttm.exception.UnauthorizedException;
import com.ttm.model.ActivityLog;
import com.ttm.model.RefreshToken;
import com.ttm.model.User;
import com.ttm.repository.RefreshTokenRepository;
import com.ttm.repository.UserRepository;
import com.ttm.security.GoogleTokenVerifier;
import com.ttm.security.JwtUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class AuthService {

    private static final List<String> AVATAR_COLORS = List.of(
            "#6366f1", "#8b5cf6", "#ec4899", "#f43f5e", "#f97316",
            "#eab308", "#22c55e", "#14b8a6", "#0ea5e9", "#3b82f6"
    );

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final ActivityService activityService;

    @Value("${app.security.max-failed-attempts:5}")
    private int maxFailedAttempts;

    @Value("${app.security.lock-duration-minutes:15}")
    private long lockDurationMinutes;

    @Value("${app.security.admin-invite-code:}")
    private String adminInviteCode;

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtils jwtUtils,
                       GoogleTokenVerifier googleTokenVerifier,
                       ActivityService activityService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.googleTokenVerifier = googleTokenVerifier;
        this.activityService = activityService;
    }

    public AuthDto.AuthResponse signup(AuthDto.SignupRequest request, String ipAddress, String userAgent) {
        String email = normalizeEmail(request.getEmail());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already registered");
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setAvatarColor(AVATAR_COLORS.get(RANDOM.nextInt(AVATAR_COLORS.size())));
        user.setLastLoginAt(LocalDateTime.now());

        long userCount = userRepository.count();
        if (userCount == 0 || isValidAdminInviteCode(request.getAdminInviteCode())) {
            user.setRole(User.Role.ADMIN);
        } else {
            // Prevent privilege escalation on public signup
            user.setRole(User.Role.MEMBER);
        }

        User saved = userRepository.save(user);
        return issueAuthTokens(saved, ipAddress, userAgent);
    }

    public AuthDto.AuthResponse login(AuthDto.LoginRequest request, String ipAddress, String userAgent) {
        String email = normalizeEmail(request.getEmail());
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!user.isActive()) {
            throw new ForbiddenException("Account is deactivated. Please contact an administrator.");
        }

        if (user.isLocked()) {
            throw new AccountLockedException("Account is temporarily locked due to multiple failed login attempts. Try again later.");
        }

        if (user.getPassword() == null || user.getPassword().isBlank()) {
            throw new UnauthorizedException("This account uses Google Sign-In. Please continue with Google.");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            recordFailedLogin(user);
            throw new UnauthorizedException("Invalid email or password");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        User saved = userRepository.save(user);

        return issueAuthTokens(saved, ipAddress, userAgent);
    }

    public AuthDto.AuthResponse authenticateWithGoogle(AuthDto.GoogleAuthRequest request,
                                                       String ipAddress, String userAgent) {
        GoogleTokenVerifier.GoogleUserInfo googleUser = googleTokenVerifier.verify(request.getIdToken());

        User user = userRepository.findByGoogleId(googleUser.subject())
                .or(() -> userRepository.findByEmail(googleUser.email()))
                .orElse(null);

        if (user != null) {
            if (!user.isActive()) {
                throw new ForbiddenException("Account is deactivated. Please contact an administrator.");
            }
            if (user.isLocked()) {
                throw new AccountLockedException("Account is temporarily locked. Try again later.");
            }

            if (user.getGoogleId() == null) {
                user.setGoogleId(googleUser.subject());
            }
            if (user.getAuthProvider() == User.AuthProvider.LOCAL) {
                user.setAuthProvider(User.AuthProvider.LOCAL_AND_GOOGLE);
            } else if (user.getAuthProvider() == null) {
                user.setAuthProvider(User.AuthProvider.GOOGLE);
            }
            if (googleUser.pictureUrl() != null && !googleUser.pictureUrl().isBlank()) {
                user.setAvatarUrl(googleUser.pictureUrl());
            }
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            user.setLastLoginAt(LocalDateTime.now());
            user.setUpdatedAt(LocalDateTime.now());
            User saved = userRepository.save(user);
            return issueAuthTokens(saved, ipAddress, userAgent);
        }

        User newUser = new User();
        newUser.setName(googleUser.name());
        newUser.setEmail(googleUser.email());
        newUser.setGoogleId(googleUser.subject());
        newUser.setAuthProvider(User.AuthProvider.GOOGLE);
        newUser.setAvatarUrl(googleUser.pictureUrl());
        newUser.setAvatarColor(AVATAR_COLORS.get(RANDOM.nextInt(AVATAR_COLORS.size())));
        newUser.setLastLoginAt(LocalDateTime.now());

        long userCount = userRepository.count();
        if (userCount == 0 || isValidAdminInviteCode(request.getAdminInviteCode())) {
            newUser.setRole(User.Role.ADMIN);
        } else {
            newUser.setRole(User.Role.MEMBER);
        }

        User saved = userRepository.save(newUser);
        return issueAuthTokens(saved, ipAddress, userAgent);
    }

    public AuthDto.AuthResponse refresh(AuthDto.RefreshTokenRequest request, String ipAddress, String userAgent) {
        String tokenHash = jwtUtils.hashToken(request.getRefreshToken().trim());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (!existing.isUsable()) {
            if (existing.isRevoked()) {
                // Token reuse detected — revoke all active refresh tokens for this user
                revokeAllRefreshTokens(existing.getUserId());
            }
            throw new UnauthorizedException("Refresh token is expired or revoked");
        }

        User user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> new UnauthorizedException("User not found"));

        if (!user.isActive()) {
            revokeAllRefreshTokens(user.getId());
            throw new ForbiddenException("Account is deactivated");
        }
        if (user.isLocked()) {
            throw new AccountLockedException("Account is temporarily locked");
        }

        // Rotate refresh token
        existing.setRevoked(true);
        existing.setRevokedAt(Instant.now());
        refreshTokenRepository.save(existing);

        return issueAuthTokens(user, ipAddress, userAgent);
    }

    public void logout(String userId, AuthDto.LogoutRequest request) {
        if (request == null || request.getRefreshToken() == null || request.getRefreshToken().isBlank()) {
            return;
        }
        String tokenHash = jwtUtils.hashToken(request.getRefreshToken().trim());
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            if (userId.equals(token.getUserId()) && !token.isRevoked()) {
                token.setRevoked(true);
                token.setRevokedAt(Instant.now());
                refreshTokenRepository.save(token);
            }
        });
    }

    public void logoutAll(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.incrementTokenVersion();
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        revokeAllRefreshTokens(userId);
    }

    public AuthDto.AuthResponse changePassword(String userId, AuthDto.ChangePasswordRequest request,
                                               String ipAddress, String userAgent) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.getPassword() == null || user.getPassword().isBlank()) {
            throw new BadRequestException("Google-authenticated accounts manage passwords via Google");
        }
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new UnauthorizedException("Current password is incorrect");
        }
        if (request.getCurrentPassword().equals(request.getNewPassword())) {
            throw new BadRequestException("New password must be different from your current password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setPasswordUpdatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        user.incrementTokenVersion();
        User saved = userRepository.save(user);

        revokeAllRefreshTokens(userId);
        activityService.log(null, null, userId, ActivityLog.Action.PASSWORD_CHANGED,
                "Changed account password and rotated active sessions", Map.of());

        return issueAuthTokens(saved, ipAddress, userAgent);
    }

    private AuthDto.AuthResponse issueAuthTokens(User user, String ipAddress, String userAgent) {
        String accessToken = jwtUtils.generateToken(
                user.getEmail(), user.getId(), user.getRole().name(), user.getTokenVersion());

        String rawRefreshToken = jwtUtils.generateRefreshTokenValue();
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setTokenHash(jwtUtils.hashToken(rawRefreshToken));
        refreshToken.setUserId(user.getId());
        refreshToken.setExpiresAt(Instant.now().plusMillis(jwtUtils.getRefreshExpiration()));
        refreshToken.setIpAddress(ipAddress);
        refreshToken.setUserAgent(userAgent != null && userAgent.length() > 255
                ? userAgent.substring(0, 255) : userAgent);
        refreshTokenRepository.save(refreshToken);

        return new AuthDto.AuthResponse(
                accessToken,
                rawRefreshToken,
                jwtUtils.getJwtExpiration(),
                UserResponse.from(user)
        );
    }

    private void recordFailedLogin(User user) {
        int attempts = user.getFailedLoginAttempts() + 1;
        user.setFailedLoginAttempts(attempts);
        if (attempts >= maxFailedAttempts) {
            user.setLockedUntil(LocalDateTime.now().plusMinutes(lockDurationMinutes));
            user.setFailedLoginAttempts(0);
        }
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    public void revokeAllRefreshTokens(String userId) {
        List<RefreshToken> activeTokens = refreshTokenRepository.findByUserIdAndRevokedFalse(userId);
        if (activeTokens.isEmpty()) return;
        Instant now = Instant.now();
        for (RefreshToken token : activeTokens) {
            token.setRevoked(true);
            token.setRevokedAt(now);
        }
        refreshTokenRepository.saveAll(activeTokens);
    }

    private boolean isValidAdminInviteCode(String provided) {
        if (adminInviteCode == null || adminInviteCode.isBlank() || provided == null || provided.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                adminInviteCode.getBytes(StandardCharsets.UTF_8),
                provided.trim().getBytes(StandardCharsets.UTF_8));
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
