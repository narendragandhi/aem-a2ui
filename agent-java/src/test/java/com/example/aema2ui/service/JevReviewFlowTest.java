package com.example.aema2ui.service;

import com.example.aema2ui.agent.AemContentAgent;
import com.example.aema2ui.agent.JevReviewAgent;
import com.example.aema2ui.model.ContentReview;
import com.example.aema2ui.model.ContentSuggestion;
import com.example.aema2ui.service.jev.JevClient;
import com.example.aema2ui.service.jev.JevDecisionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JevReviewFlowTest {
    @Test void activeTaskServiceRunsActionAndReturnsReviewArtifactAndSummary() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        var generation = mock(LlmService.class);
        var templates = mock(AemContentAgent.class);
        var review = mock(JevReviewAgent.class);
        var draft = ContentSuggestion.builder().title("Tools").description("Tools for teams.")
                .imageUrl("/hero.jpg").build();
        when(templates.generateTemplateContent(anyString(), isNull())).thenReturn(draft);
        when(review.review(draft)).thenReturn(new ContentReview(ContentReview.Status.UNAVAILABLE,
                ContentReview.Route.DEEPER_ANALYSIS, "provider_unavailable", null, null, null, null));
        var service = new ContentSuggestionService(new A2UIMessageBuilder(), generation, mapper, templates, review);
        var result = service.generateMultipleSuggestions("hero", 1);
        verify(review).review(draft);
        assertTrue(mapper.writeValueAsString(result.artifacts()).contains("DEEPER_ANALYSIS"));
        assertTrue(mapper.writeValueAsString(result.messages()).contains("Further review needed"));
    }

    @Test void disabledModeKeepsPreviousResponseShape() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        var generation = mock(LlmService.class);
        var templates = mock(AemContentAgent.class);
        var draft = ContentSuggestion.builder().title("Tools").description("Tools for teams.").build();
        when(templates.generateTemplateContent(anyString(), isNull())).thenReturn(draft);
        var client = mock(JevClient.class);
        var action = new JevReviewAgent(mock(BrandConfigService.class), new BrandValidationService(),
                new JevDecisionService(client, false, "jev-1.13.0"));
        var service = new ContentSuggestionService(new A2UIMessageBuilder(), generation, mapper, templates, action);
        var result = service.generateMultipleSuggestions("hero", 1);
        assertNull(draft.getReview());
        assertEquals(3, result.messages().size());
        assertFalse(mapper.writeValueAsString(result.messages()).contains("review_summary"));
        verifyNoInteractions(client);
    }
}
