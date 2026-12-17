package com.trading.backend.auth;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {

    public record RequestResetBody(@NotBlank @Email String email) { }

    public record ConfirmResetBody(
        @NotBlank String token,
        @NotBlank @Size(min = 8, max = 100) String newPassword) { }

    private final PasswordResetService resets;

    public PasswordResetController(PasswordResetService resets) {
        this.resets = resets;
    }

    /** Always 202, whether or not the email has an account. */
    @PostMapping("/request")
    public ResponseEntity<Void> request(@Valid @RequestBody RequestResetBody body) {
        resets.requestReset(body.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/confirm")
    public ResponseEntity<Void> confirm(@Valid @RequestBody ConfirmResetBody body) {
        resets.confirmReset(body.token(), body.newPassword());
        return ResponseEntity.noContent().build();
    }
}
