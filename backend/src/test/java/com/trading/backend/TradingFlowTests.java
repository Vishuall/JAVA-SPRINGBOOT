package com.trading.backend;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class TradingFlowTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    /** Registers a unique user and returns its JWT. */
    private String registerAndGetToken(String prefix) throws Exception {
        String body = """
            {"email":"%s@example.com","password":"password123","fullName":"Test Trader"}
            """.formatted(prefix + System.nanoTime());
        MvcResult res = mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void registerBuyAndSeePositionInPortfolio() throws Exception {
        String token = registerAndGetToken("buyer");

        mvc.perform(post("/api/orders")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"symbol\":\"AAPL\",\"side\":\"BUY\",\"quantity\":10}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("FILLED"))
            .andExpect(jsonPath("$.quantity").value(10));

        mvc.perform(get("/api/portfolio").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.holdings", hasSize(1)))
            .andExpect(jsonPath("$.holdings[0].symbol").value("AAPL"))
            .andExpect(jsonPath("$.holdings[0].quantity").value(10))
            .andExpect(jsonPath("$.cashBalance", greaterThan(0.0)));
    }

    @Test
    void buyingMoreCashThanAvailableIsRejected() throws Exception {
        String token = registerAndGetToken("broke");

        // Starting cash is 100000; 1000 shares of a ~$400 stock is well above that.
        mvc.perform(post("/api/orders")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"symbol\":\"MSFT\",\"side\":\"BUY\",\"quantity\":1000}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void sellingMoreThanOwnedIsRejected() throws Exception {
        String token = registerAndGetToken("seller");

        mvc.perform(post("/api/orders")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"symbol\":\"TSLA\",\"side\":\"SELL\",\"quantity\":1}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void protectedEndpointsRequireToken() throws Exception {
        mvc.perform(get("/api/portfolio")).andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithWrongPasswordIsRejected() throws Exception {
        registerAndGetToken("login");
        mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody@example.com\",\"password\":\"wrongpass\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void stocksEndpointListsSymbols() throws Exception {
        String token = registerAndGetToken("viewer");
        mvc.perform(get("/api/stocks").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(5)));
    }
}
