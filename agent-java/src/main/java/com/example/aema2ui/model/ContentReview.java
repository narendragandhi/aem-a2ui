package com.example.aema2ui.model;

import java.util.Map;

/** Advisory result produced by the review action, never a publish authorization. */
public record ContentReview(Status status, Route route, String reason, String model,
                            Signals signals, Long inputTokens, BrandValidationResult brandValidation) {
    public enum Status { DISABLED, DETERMINISTIC, ASSESSED, UNAVAILABLE }
    public enum Route { NOT_EVALUATED, STANDARD_REVIEW, SPECIALIST_REVIEW, DEEPER_ANALYSIS, BLOCKED }
    public record Signals(double tone, double toneConfidence, Map<String, Double> toneProbabilities,
                          double unsupportedClaimProbability, String category,
                          double categoryConfidence, Map<String, Double> categoryProbabilities) {}

    public String summary() {
        return switch (route) {
            case NOT_EVALUATED -> "Content assessment is disabled.";
            case STANDARD_REVIEW -> "Ready for standard editorial review.";
            case SPECIALIST_REVIEW -> "Specialist review recommended for content claims.";
            case DEEPER_ANALYSIS -> "Further review needed before using this content.";
            case BLOCKED -> "Brand rules require corrections before using this content.";
        };
    }
}
