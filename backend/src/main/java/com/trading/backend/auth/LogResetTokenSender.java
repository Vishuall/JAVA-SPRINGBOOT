package com.trading.backend.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Development sender: prints the reset link in the backend log window. */
@Component
class LogResetTokenSender implements ResetTokenSender {

    private static final Logger log = LoggerFactory.getLogger(LogResetTokenSender.class);

    @Override
    public void send(String email, String resetUrl) {
        log.warn("PASSWORD RESET LINK for {}: {}", email, resetUrl);
    }
}
