package com.ttm.controller;

import com.ttm.dto.AuthDto;
import com.ttm.security.GoogleTokenVerifier;
import com.ttm.security.RateLimitFilter;
import com.ttm.security.SecurityUtils;
import com.ttm.security.UserPrincipal;
import com.ttm.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final GoogleTokenVerifier googleTokenVerifier;

    public AuthController(AuthService authService, GoogleTokenVerifier googleTokenVerifier) {
        this.authService = authService;
        this.googleTokenVerifier = googleTokenVerifier;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "OK"));
    }

    @GetMapping("/providers")
    public ResponseEntity<Map<String, Object>> providers() {
        return ResponseEntity.ok(Map.of(
                "googleEnabled", googleTokenVerifier.isConfigured(),
                "googleClientId", googleTokenVerifier.getClientId()
        ));
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthDto.AuthResponse> signup(
            @Valid @RequestBody AuthDto.SignupRequest request,
            HttpServletRequest httpRequest) {
        AuthDto.AuthResponse response = authService.signup(
                request,
                RateLimitFilter.resolveClientIp(httpRequest),
                httpRequest.getHeader("User-Agent")
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDto.AuthResponse> login(
            @Valid @RequestBody AuthDto.LoginRequest request,
            HttpServletRequest httpRequest) {
        AuthDto.AuthResponse response = authService.login(
                request,
                RateLimitFilter.resolveClientIp(httpRequest),
                httpRequest.getHeader("User-Agent")
        );
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @PostMapping("/google")
    public ResponseEntity<AuthDto.AuthResponse> googleAuth(
            @Valid @RequestBody AuthDto.GoogleAuthRequest request,
            HttpServletRequest httpRequest) {
        AuthDto.AuthResponse response = authService.authenticateWithGoogle(
                request,
                RateLimitFilter.resolveClientIp(httpRequest),
                httpRequest.getHeader("User-Agent")
        );
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthDto.AuthResponse> refresh(
            @Valid @RequestBody AuthDto.RefreshTokenRequest request,
            HttpServletRequest httpRequest) {
        AuthDto.AuthResponse response = authService.refresh(
                request,
                RateLimitFilter.resolveClientIp(httpRequest),
                httpRequest.getHeader("User-Agent")
        );
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
            @RequestBody(required = false) AuthDto.LogoutRequest request) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        authService.logout(principal.getId(), request);
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Map<String, String>> logoutAll() {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        authService.logoutAll(principal.getId());
        return ResponseEntity.ok(Map.of("message", "All sessions revoked successfully"));
    }

    @PostMapping("/change-password")
    public ResponseEntity<AuthDto.AuthResponse> changePassword(
            @Valid @RequestBody AuthDto.ChangePasswordRequest request,
            HttpServletRequest httpRequest) {
        UserPrincipal principal = SecurityUtils.requireCurrentUser();
        AuthDto.AuthResponse response = authService.changePassword(
                principal.getId(),
                request,
                RateLimitFilter.resolveClientIp(httpRequest),
                httpRequest.getHeader("User-Agent")
        );
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }
}
