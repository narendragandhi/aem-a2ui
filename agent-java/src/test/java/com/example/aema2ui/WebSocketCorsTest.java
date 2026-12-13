package com.example.aema2ui;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "aem.enabled=false",
        "cors.allowed-origins=http://localhost:5173",
        "cors.allow-credentials=true"
})
@AutoConfigureMockMvc
class WebSocketCorsTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void sockJsAllowsConfiguredCredentialedOrigin() throws Exception {
        mvc.perform(get("/ws/info").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andExpect(jsonPath("$.websocket").value(true));
    }

    @Test
    void sockJsRejectsUntrustedOrigin() throws Exception {
        mvc.perform(get("/ws/info").header("Origin", "https://untrusted.example"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
