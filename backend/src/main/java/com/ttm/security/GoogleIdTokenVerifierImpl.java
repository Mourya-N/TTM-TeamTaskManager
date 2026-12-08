package com.ttm.security;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.ttm.exception.BadRequestException;
import com.ttm.exception.UnauthorizedException;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;

@Component
public class GoogleIdTokenVerifierImpl implements GoogleTokenVerifier {

    @Value("${app.google.client-id:}")
    private String googleClientId;

    private GoogleIdTokenVerifier verifier;

    @PostConstruct
    void init() {
        if (isConfigured()) {
            verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                    .setAudience(Collections.singletonList(googleClientId.trim()))
                    .build();
        }
    }

    @Override
    public boolean isConfigured() {
        return googleClientId != null && !googleClientId.isBlank();
    }

    @Override
    public String getClientId() {
        return isConfigured() ? googleClientId.trim() : "";
    }

    @Override
    public GoogleUserInfo verify(String idTokenString) {
        if (!isConfigured() || verifier == null) {
            throw new BadRequestException("Google Sign-In is not configured on the server");
        }
        if (idTokenString == null || idTokenString.isBlank()) {
            throw new UnauthorizedException("Missing Google ID token");
        }

        try {
            GoogleIdToken idToken = verifier.verify(idTokenString.trim());
            if (idToken == null) {
                throw new UnauthorizedException("Invalid or expired Google ID token");
            }
            GoogleIdToken.Payload payload = idToken.getPayload();
            String subject = payload.getSubject();
            String email = payload.getEmail();
            boolean emailVerified = Boolean.TRUE.equals(payload.getEmailVerified());
            String name = (String) payload.get("name");
            String picture = (String) payload.get("picture");

            if (email == null || email.isBlank() || !emailVerified) {
                throw new UnauthorizedException("Google account email is not verified");
            }

            return new GoogleUserInfo(
                    subject,
                    email.trim().toLowerCase(),
                    true,
                    (name != null && !name.isBlank()) ? name.trim() : email.split("@")[0],
                    picture
            );
        } catch (GeneralSecurityException | IOException e) {
            throw new UnauthorizedException("Failed to verify Google ID token");
        }
    }
}
