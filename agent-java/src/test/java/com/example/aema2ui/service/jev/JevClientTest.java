package com.example.aema2ui.service.jev;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class JevClientTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test void httpContractUsesBearerPostAndValidatesResponse() throws Exception {
        AtomicReference<String> method = new AtomicReference<>();
        AtomicReference<String> auth = new AtomicReference<>();
        AtomicReference<String> request = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/systemone", exchange -> {
            method.set(exchange.getRequestMethod());
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            request.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = JevDecisionServiceTest.RESPONSE.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            var result = client(server, Duration.ofSeconds(2)).evaluate(Map.of("model", "jev-1.13.0"));
            assertEquals("POST", method.get());
            assertEquals("Bearer test-only", auth.get());
            assertEquals("jev-1.13.0", mapper.readTree(request.get()).path("model").asText());
            assertEquals(200, result.path("usage").path("input_tokens").asInt());
        } finally { server.stop(0); }
    }

    @Test void failuresAndMalformedJsonAreSanitized() throws Exception {
        for (int status : new int[] {200, 401, 429, 529}) {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/v1/systemone", exchange -> {
                byte[] bytes = "secret-body not-json".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            try {
                IOException e = assertThrows(IOException.class,
                        () -> client(server, Duration.ofSeconds(2)).evaluate(Map.of()));
                assertFalse(e.getMessage().contains("secret-body"));
                assertNull(e.getCause());
            } finally { server.stop(0); }
        }
    }

    @Test void rejectsInvalidFieldsAndDistributions() throws Exception {
        for (String field : new String[] {"tone", "review_category", "unsupported_claim"}) {
            ObjectNode body = (ObjectNode) mapper.readTree(JevDecisionServiceTest.RESPONSE);
            ((ObjectNode) body.path("answers")).remove(field);
            assertThrows(IllegalArgumentException.class, () -> JevClient.validate(body));
        }
        ObjectNode bad = (ObjectNode) mapper.readTree(JevDecisionServiceTest.RESPONSE);
        ((ObjectNode) bad.path("answers").path("review_category").path("probabilities")).put("standard", 0.5);
        assertThrows(IllegalArgumentException.class, () -> JevClient.validate(bad));
    }

    @Test void missingKeyFailsBeforeSending() {
        assertThrows(IOException.class, () -> new JevClient(mapper, "").evaluate(Map.of()));
    }

    @Test void timeoutIsBounded() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/systemone", exchange -> {
            try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            exchange.close();
        });
        server.start();
        try {
            assertThrows(IOException.class, () -> client(server, Duration.ofMillis(50)).evaluate(Map.of()));
        } finally { server.stop(0); }
    }

    private JevClient client(HttpServer server, Duration timeout) {
        return new JevClient(mapper, "test-only",
                URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/systemone"), timeout);
    }
}
