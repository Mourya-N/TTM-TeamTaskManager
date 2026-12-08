package com.ttm.security;

public interface GoogleTokenVerifier {

    record GoogleUserInfo(
            String subject,
            String email,
            boolean emailVerified,
            String name,
            String pictureUrl
    ) {}

    boolean isConfigured();

    String getClientId();

    GoogleUserInfo verify(String idToken);
}
