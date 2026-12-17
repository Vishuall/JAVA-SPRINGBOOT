package com.trading.backend.auth;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PasswordResetTests {

    @Autowired
    private MockMvc mvc;

    /** Replaces the log sender so the test can read the reset link. */
    @MockitoBean
    private ResetTokenSender sender;

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    private String register(String email, String password) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\",\"fullName\":\"Reset Test\"}".formatted(email, password)))
            .andExpect(status().isOk());
        return email;
    }

    private String requestResetAndGetToken(String email) throws Exception {
        mvc.perform(post("/api/auth/password-reset/request").contentType(JSON)
                .content("{\"email\":\"%s\"}".formatted(email)))
            .andExpect(status().isAccepted());

        ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        verify(sender).send(eq(email), url.capture());
        return url.getValue().substring(url.getValue().indexOf("token=") + "token=".length());
    }

    @Test
    void resetLetsUserSetNewPasswordOnce() throws Exception {
        String email = register("reset" + System.nanoTime() + "@example.com", "oldpassword1");

        String token = requestResetAndGetToken(email);

        mvc.perform(post("/api/auth/password-reset/confirm").contentType(JSON)
                .content("{\"token\":\"%s\",\"newPassword\":\"newpassword2\"}".formatted(token)))
            .andExpect(status().isNoContent());

        // New password works, old one does not.
        mvc.perform(post("/api/auth/login").contentType(JSON)
                .content("{\"email\":\"%s\",\"password\":\"newpassword2\"}".formatted(email)))
            .andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(JSON)
                .content("{\"email\":\"%s\",\"password\":\"oldpassword1\"}".formatted(email)))
            .andExpect(status().isUnauthorized());

        // The same link cannot be used twice.
        mvc.perform(post("/api/auth/password-reset/confirm").contentType(JSON)
                .content("{\"token\":\"%s\",\"newPassword\":\"anotherpass3\"}".formatted(token)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void unknownEmailGetsSameResponseAndNoLink() throws Exception {
        mvc.perform(post("/api/auth/password-reset/request").contentType(JSON)
                .content("{\"email\":\"nobody-here@example.com\"}"))
            .andExpect(status().isAccepted());

        verify(sender, times(0)).send(anyString(), anyString());
    }

    @Test
    void invalidTokenIsRejected() throws Exception {
        mvc.perform(post("/api/auth/password-reset/confirm").contentType(JSON)
                .content("{\"token\":\"not-a-real-token\",\"newPassword\":\"newpassword2\"}"))
            .andExpect(status().isBadRequest());
    }
}
