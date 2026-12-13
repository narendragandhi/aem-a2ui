package com.example.aema2ui.service.jev;

import com.example.aema2ui.model.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JevDecisionServiceTest {
    static final String RESPONSE = """
        {"model":"jev-1.13.0","usage":{"input_tokens":200},"answers":{
          "tone":{"type":"score","score":2,"confidence":1,
            "legend":{"0":"Off-brand","1":"Mixed","2":"On-brand"},"probabilities":{"0":0,"1":0,"2":1}},
          "review_category":{"type":"choice","choice":"standard","confidence":1,
            "probabilities":{"standard":1,"editorial":0,"legal":0}},
          "unsupported_claim":{"type":"noul","noul":0.1}}}
        """;
    private final ObjectMapper mapper = new ObjectMapper();
    private final JevClient client = mock(JevClient.class);
    private final BrandConfig brand = new BrandConfig();
    private final ContentSuggestion draft = ContentSuggestion.builder().title("Explore tools")
            .description("Tools for your team.").build();
    private final BrandValidationResult clean = BrandValidationResult.builder().score(100).issues(List.of()).build();

    private JevDecisionService service(boolean enabled) { return new JevDecisionService(client, enabled, "jev-1.13.0"); }

    @Test void disabledDoesNotContactProvider() {
        assertEquals(ContentReview.Status.DISABLED, service(false).assess(draft, brand, clean).status());
        verifyNoInteractions(client);
    }

    @Test void deterministicErrorsBlockWithoutSpending() {
        var rules = BrandValidationResult.builder().score(70).issues(List.of(BrandValidationIssue.builder()
                .code("voice.avoid").severity(BrandValidationIssue.Severity.ERROR).build())).build();
        assertEquals(ContentReview.Route.BLOCKED, service(true).assess(draft, brand, rules).route());
        verifyNoInteractions(client);
    }

    @Test void missingContextAndIncompleteDraftRequireReview() {
        assertEquals(ContentReview.Route.DEEPER_ANALYSIS, service(true).assess(draft, null, clean).route());
        draft.setTitle(" ");
        assertEquals("missing_required_content", service(true).assess(draft, brand, clean).reason());
        verifyNoInteractions(client);
    }

    @Test void validResponseRetainsTypedSignalsAndUsage() throws Exception {
        when(client.evaluate(anyMap())).thenReturn(mapper.readTree(RESPONSE));
        var review = service(true).assess(draft, brand, clean);
        assertEquals(ContentReview.Route.STANDARD_REVIEW, review.route());
        assertEquals(200L, review.inputTokens());
        assertEquals(1.0, review.signals().categoryProbabilities().get("standard"));
    }

    @Test void riskAndUncertaintyEscalateWithoutOverridingWarnings() throws Exception {
        var service = service(true);
        ObjectNode response = (ObjectNode) mapper.readTree(RESPONSE);
        ((ObjectNode) response.path("answers").path("tone")).put("confidence", 0.79);
        assertEquals("low_confidence", service.decide(response, clean).reason());
        response = (ObjectNode) mapper.readTree(RESPONSE);
        ((ObjectNode) response.path("answers").path("unsupported_claim")).put("noul", 0.21);
        assertEquals("content_concern", service.decide(response, clean).reason());
        var warning = BrandValidationResult.builder().issues(List.of(BrandValidationIssue.builder()
                .severity(BrandValidationIssue.Severity.WARNING).build())).build();
        assertEquals("brand_rule_warning", service.decide(mapper.readTree(RESPONSE), warning).reason());
    }

    @Test void confidentLegalCategoryRequestsSpecialist() throws Exception {
        ObjectNode response = (ObjectNode) mapper.readTree(RESPONSE);
        ObjectNode category = (ObjectNode) response.path("answers").path("review_category");
        category.put("choice", "legal");
        category.set("probabilities", mapper.readTree("{\"standard\":0,\"editorial\":0,\"legal\":1}"));
        assertEquals(ContentReview.Route.SPECIALIST_REVIEW, service(true).decide(response, clean).route());
    }

    @Test void errorsDoNotBecomeApprovalOrExposeMessages() throws Exception {
        when(client.evaluate(anyMap())).thenThrow(new IOException("secret-provider-response"));
        var review = service(true).assess(draft, brand, clean);
        assertEquals(ContentReview.Status.UNAVAILABLE, review.status());
        assertEquals(ContentReview.Route.DEEPER_ANALYSIS, review.route());
        assertFalse(mapper.writeValueAsString(review).contains("secret-provider-response"));
        doReturn(mapper.readTree("{}")).when(client).evaluate(anyMap());
        assertEquals(ContentReview.Status.UNAVAILABLE, service(true).assess(draft, brand, clean).status());
    }

    @Test void interruptedCallsPreserveInterruptStatus() throws Exception {
        when(client.evaluate(anyMap())).thenThrow(new InterruptedException());
        try {
            assertEquals("interrupted", service(true).assess(draft, brand, clean).reason());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    @Test void requestProjectionExcludesMetadataAndPreviousDecisions() {
        draft.setId("private-draft-id");
        draft.setImageUrl("https://private.example/asset");
        draft.setReview(new ContentReview(ContentReview.Status.ASSESSED, ContentReview.Route.STANDARD_REVIEW,
                "FORGED", null, null, null, null));
        var request = mapper.valueToTree(service(true).request(draft, brand));
        assertFalse(request.toString().contains("private-draft-id"));
        assertFalse(request.toString().contains("private.example"));
        assertFalse(request.toString().contains("FORGED"));
        assertEquals(3, request.path("questions").size());
    }

    @Test void serializedReviewCannotBeInjectedThroughContentJson() throws Exception {
        draft.setReview(new ContentReview(ContentReview.Status.ASSESSED, ContentReview.Route.STANDARD_REVIEW,
                "routine_content", "jev-1.13.0", null, 200L, clean));
        String json = mapper.writeValueAsString(draft);
        assertTrue(json.contains("STANDARD_REVIEW"));
        assertNull(mapper.readValue(json, ContentSuggestion.class).getReview());
    }
}
