package com.example.aema2ui.service;

import com.example.aema2ui.config.AemConfig;
import com.example.aema2ui.controller.CampaignController;
import com.example.aema2ui.controller.CampaignController.*;
import com.example.aema2ui.model.ContentSuggestion;
import com.example.aema2ui.service.aem.AemContentClient;
import com.example.aema2ui.service.aem.AemHttpClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class CampaignControllerTest {
    private static final String HOME = "/content/wknd/us/en";
    private static final String IMAGE = "/content/dam/wknd-shared/hiking.jpg";
    private final AemHttpClient author = mock(AemHttpClient.class);
    private final AemContentClient pages = mock(AemContentClient.class);
    private final ReviewService reviews = mock(ReviewService.class);
    private final LlmService llm = mock(LlmService.class);
    private final CampaignController controller = new CampaignController(llm, new A2UIMessageBuilder(),
        mock(BrandConfigService.class), new BrandValidationService(), new AemComponentMappingService(),
        pages, author, mock(AemConfig.class), reviews);

    private Campaign campaign(String title) {
        when(author.isConnected()).thenReturn(true);
        when(author.get(IMAGE + ".json")).thenReturn(new ObjectMapper().createObjectNode().put("jcr:primaryType", "dam:Asset"));
        var item = ContentSuggestion.builder().title(title).description("Walk the ridge.")
            .ctaText("Visit WKND").ctaUrl(HOME + ".html").imageUrl(IMAGE).build();
        return new Campaign(HOME, Collections.nCopies(3, item));
    }

    @Test
    void rejectsIncompleteModelOutput() {
        when(llm.isEnabled()).thenReturn(true);
        when(llm.generateObject(anyString(), eq(Plan.class))).thenReturn(new Plan(List.of(new Copy("Only one", "Story"))));
        assertThat(controller.generate(new Brief("Walk")).getStatusCode().value()).isEqualTo(502);
    }

    @Test
    void rejectsParentTraversalAndMissingAssets() {
        var valid = campaign("Explore the valley");
        assertThat(controller.submit(new Campaign(HOME + "/../other", valid.sections())).getStatusCode().value()).isEqualTo(400);
        when(author.get(IMAGE + ".json")).thenThrow(new IllegalStateException());
        assertThat(controller.submit(valid).getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(pages, reviews);
    }

    @Test
    void enforcesRulesEvenWithoutPriorCheck() {
        assertThat(controller.submit(campaign("Guaranteed hiking")).getStatusCode().value()).isEqualTo(422);
        verifyNoInteractions(pages, reviews);
    }

    @Test
    void failedPageVerificationCannotStartReview() {
        when(pages.createTeaserPage(eq(HOME), anyList())).thenThrow(new IllegalStateException());
        assertThat(controller.submit(campaign("Explore the valley")).getStatusCode().value()).isEqualTo(502);
        verifyNoInteractions(reviews);
    }
}
