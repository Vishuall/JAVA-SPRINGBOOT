package com.trading.backend.auth;

/**
 * Delivers a password-reset link to the user. The development version only logs it.
 * Replace the implementation with an email sender when a mail service is set up.
 */
public interface ResetTokenSender {

    void send(String email, String resetUrl);
}
