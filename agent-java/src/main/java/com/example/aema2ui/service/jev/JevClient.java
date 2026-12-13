package com.example.aema2ui.service.jev;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

/** Small HTTP adapter for TypeSafe's System One endpoint. No generative SDK required. */
@Component
public final class JevClient {
    public static final URI ENDPOINT = URI.create("https://api.typesafe.ai/v1/systemone");
    private final ObjectMapper mapper;
    private final HttpClient http;
    private final URI endpoint;
    private final String key;
    private final Duration timeout;

    @Autowired
    public JevClient(ObjectMapper mapper, @Value("${aem.agent.jev.api-key:}") String key) {
        this(mapper, key, ENDPOINT, Duration.ofSeconds(20));
    }

    // Local HTTP endpoint is used only by contract tests; application always uses HTTPS ENDPOINT.
    JevClient(ObjectMapper mapper, String key, URI endpoint, Duration timeout) {
        this.mapper = mapper;
        this.key = key;
        this.endpoint = endpoint;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    public JsonNode evaluate(Map<String, Object> request) throws IOException, InterruptedException {
        if (key == null || key.isBlank()) {
            throw new IOException("TypeSafe credentials unavailable");
        }
        HttpRequest call = HttpRequest.newBuilder(endpoint).timeout(timeout)
                .header("Authorization", "Bearer " + key).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(request))).build();
        HttpResponse<String> response = http.send(call, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            // Never echo response bodies, which can contain submitted content or credentials.
            throw new IOException("TypeSafe HTTP " + response.statusCode());
        }
        try {
            JsonNode body = mapper.readTree(response.body());
            validate(body);
            return body;
        } catch (IOException | RuntimeException e) {
            throw new IOException("Invalid TypeSafe response");
        }
    }

    public static void validate(JsonNode body) {
        require(body != null && body.path("model").isTextual() && !body.path("model").asText().isBlank());
        JsonNode answers = body.path("answers");
        JsonNode category = answers.path("review_category");
        require("choice".equals(category.path("type").asText()));
        Set<String> options = Set.of("standard", "editorial", "legal");
        require(options.contains(category.path("choice").asText()));
        probability(category.path("confidence"));
        distribution(category.path("probabilities"), options);
        double chosen = category.path("probabilities").path(category.path("choice").asText()).asDouble();
        category.path("probabilities").forEach(p -> require(p.asDouble() <= chosen + 1e-6));
        JsonNode tone = answers.path("tone");
        require("score".equals(tone.path("type").asText()));
        probability(tone.path("confidence"));
        distribution(tone.path("probabilities"), Set.of("0", "1", "2"));
        double weighted = tone.path("probabilities").path("1").asDouble()
                + 2 * tone.path("probabilities").path("2").asDouble();
        require(tone.path("score").isNumber() && Double.isFinite(tone.path("score").asDouble())
                && Math.abs(tone.path("score").asDouble() - weighted) < 0.01);
        for (String level : Set.of("0", "1", "2")) {
            require(tone.path("legend").path(level).isTextual());
        }
        require("noul".equals(answers.path("unsupported_claim").path("type").asText()));
        probability(answers.path("unsupported_claim").path("noul"));
        JsonNode tokens = body.path("usage").path("input_tokens");
        require(tokens.isIntegralNumber() && tokens.canConvertToLong() && tokens.asLong() >= 0);
    }

    private static void distribution(JsonNode node, Set<String> keys) {
        require(node.isObject() && node.size() == keys.size());
        double sum = 0;
        for (String key : keys) {
            probability(node.path(key));
            sum += node.path(key).asDouble();
        }
        require(Math.abs(sum - 1) < 0.001);
    }

    private static void probability(JsonNode node) {
        require(node.isNumber() && Double.isFinite(node.asDouble()) && node.asDouble() >= 0 && node.asDouble() <= 1);
    }

    private static void require(boolean valid) {
        if (!valid) {
            throw new IllegalArgumentException("Invalid TypeSafe response");
        }
    }
}
