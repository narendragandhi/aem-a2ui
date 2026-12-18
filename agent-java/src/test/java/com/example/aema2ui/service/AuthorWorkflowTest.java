package com.example.aema2ui.service;

import com.example.aema2ui.config.AemConfig;
import com.example.aema2ui.model.Review;
import com.example.aema2ui.model.ReviewStatus;
import com.example.aema2ui.service.aem.AemHttpClient;
import com.example.aema2ui.service.aem.AemWorkflowClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthorWorkflowTest {
    private final AemHttpClient http = mock(AemHttpClient.class);
    private final AemConfig config = mock(AemConfig.class);
    private final ReviewService reviews = mock(ReviewService.class);
    private final WorkflowService service = new WorkflowService(config, http, new AemWorkflowClient(http, config), reviews);
    private static final String MODEL = "/var/workflow/models/test-review";
    private static final String PAGE = "/content/wknd/us/en/a2ui-test";

    @BeforeEach
    void setup() throws Exception {
        when(config.isEnabled()).thenReturn(true);
        when(http.isConnected()).thenReturn(true);
        when(http.get("/etc/workflow/models.json")).thenReturn(new ObjectMapper().readTree(
            "[{\"uri\":\"" + MODEL + "\"}]"));
        when(reviews.getReview("review")).thenReturn(Optional.of(
            Review.builder().contentId("draft").status(ReviewStatus.APPROVED).build()));
    }

    @Test
    void passesModelAndPayloadToAuthor() {
        var result = service.submitToWorkflow("draft", PAGE, MODEL, "test", Map.of("reviewId", "review"));
        assertThat(result.getMetadata()).containsEntry("realAem", true);
        verify(http).postForm(eq("/etc/workflow/instances"), argThat(values ->
            MODEL.equals(values.get("model")) && PAGE.equals(values.get("payload"))));
    }

    @Test
    void mismatchedApprovalCannotSubmit() {
        assertThatThrownBy(() -> service.submitToWorkflow("other", PAGE, MODEL, "test", Map.of("reviewId", "review")))
            .isInstanceOf(IllegalArgumentException.class);
        verify(http, never()).postForm(anyString(), anyMap());
    }

    @Test
    void authorFailureDoesNotStartSimulatedWorkflow() {
        when(http.postForm(anyString(), anyMap())).thenThrow(new RuntimeException("unavailable"));
        assertThatThrownBy(() -> service.submitToWorkflow("draft", PAGE, MODEL, "test", Map.of("reviewId", "review")))
            .isInstanceOf(IllegalStateException.class);
        assertThat(service.getAllWorkflows()).isEmpty();
    }
}
