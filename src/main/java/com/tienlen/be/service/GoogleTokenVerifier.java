package com.tienlen.be.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.tienlen.be.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Verifies a Google ID token: signature, issuer, expiry and, most importantly,
 * that it was issued for this application (audience).
 */
@Slf4j
@Component
public class GoogleTokenVerifier {

    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifier(@Value("${google.client-id:}") String clientId) {
        if (clientId == null || clientId.isBlank()) {
            log.warn("google.client-id is not set, Google sign-in is disabled");
            this.verifier = null;
            return;
        }
        this.verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(List.of(clientId.trim()))
                .build();
    }

    public GoogleIdToken.Payload verify(String idToken) {
        if (verifier == null) {
            throw new BadRequestException("Đăng nhập Google chưa được cấu hình");
        }
        try {
            GoogleIdToken token = verifier.verify(idToken);
            if (token != null
                    && token.getPayload().getEmail() != null
                    && Boolean.TRUE.equals(token.getPayload().getEmailVerified())) {
                return token.getPayload();
            }
        } catch (Exception e) {
            log.warn("Google token verification failed: {}", e.toString());
        }
        throw new BadRequestException("Xác nhận Google Token thất bại. Vui lòng thử lại.");
    }
}
