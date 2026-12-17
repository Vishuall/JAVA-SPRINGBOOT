package com.trading.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PasswordResetService {

    static final Duration TTL = Duration.ofMinutes(30);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAccountRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final ResetTokenSender sender;
    private final String frontendUrl;

    public PasswordResetService(UserAccountRepository users, PasswordResetTokenRepository tokens,
                                PasswordEncoder passwordEncoder, ResetTokenSender sender,
                                @Value("${app.frontend-url}") String frontendUrl) {
        this.users = users;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.sender = sender;
        this.frontendUrl = frontendUrl;
    }

    /**
     * Creates a single-use reset token and sends the link. Does nothing for unknown emails,
     * so the response never reveals whether an account exists.
     */
    @Transactional
    public void requestReset(String email) {
        users.findByEmail(normalize(email)).ifPresent(user -> {
            byte[] raw = new byte[32];
            RANDOM.nextBytes(raw);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
            tokens.save(new PasswordResetToken(user.getId(), sha256(token), Instant.now().plus(TTL)));
            sender.send(user.getEmail(), frontendUrl + "/reset-password?token=" + token);
        });
    }

    /** Sets a new password if the token is valid, unexpired and unused. */
    @Transactional
    public void confirmReset(String token, String newPassword) {
        PasswordResetToken reset = tokens.findByTokenHash(sha256(token))
            .orElseThrow(() -> invalidLink());
        Instant now = Instant.now();
        if (reset.getUsedAt() != null || now.isAfter(reset.getExpiresAt())) {
            throw invalidLink();
        }

        UserAccount user = users.findById(reset.getUserId()).orElseThrow(() -> invalidLink());
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        reset.markUsed(now);

        // Retire any other outstanding links for this user.
        tokens.findByUserIdAndUsedAtIsNull(user.getId()).forEach(t -> t.markUsed(now));
    }

    private static ResponseStatusException invalidLink() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "This reset link is invalid or has expired");
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase();
    }

    static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
