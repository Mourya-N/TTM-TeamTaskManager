package com.ttm.security;

import com.ttm.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilsTest {

    private JwtUtils jwtUtils;

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "jwtSecret", "UnitTestJwtSecretKey_AtLeast32BytesLong!");
        ReflectionTestUtils.setField(jwtUtils, "jwtExpiration", 3600000L);
        ReflectionTestUtils.setField(jwtUtils, "refreshExpiration", 604800000L);
        jwtUtils.validateSecret();
    }

    @Test
    void accessToken_validatesMatchingPrincipalAndRejectsStaleTokenVersion() {
        User user = new User();
        user.setId("u1");
        user.setEmail("alice@example.com");
        user.setRole(User.Role.MEMBER);
        user.setTokenVersion(1);
        user.setActive(true);

        String token = jwtUtils.generateToken(user.getEmail(), user.getId(), user.getRole().name(), 1);
        assertTrue(jwtUtils.isTokenValid(token, new UserPrincipal(user)));

        // Increment tokenVersion (e.g. logout-all or password change)
        user.incrementTokenVersion();
        assertFalse(jwtUtils.isTokenValid(token, new UserPrincipal(user)));
    }

    @Test
    void validateSecret_rejectsShortSecret() {
        JwtUtils weak = new JwtUtils();
        ReflectionTestUtils.setField(weak, "jwtSecret", "too-short");
        assertThrows(IllegalStateException.class, weak::validateSecret);
    }

    @Test
    void hashToken_isDeterministicAndDifferentFromRaw() {
        String raw = jwtUtils.generateRefreshTokenValue();
        String hash1 = jwtUtils.hashToken(raw);
        String hash2 = jwtUtils.hashToken(raw);

        assertNotEquals(raw, hash1);
        assertEquals(hash1, hash2);
        assertEquals(64, hash1.length());
    }
}
