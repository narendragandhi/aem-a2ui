package com.example.aema2ui.controller;

import com.example.aema2ui.config.AemConfig;
import com.example.aema2ui.model.BrandConfig;
import com.example.aema2ui.model.ContentSuggestion;
import com.example.aema2ui.service.AemComponentMappingService;
import com.example.aema2ui.service.AemIntegrationService;
import com.example.aema2ui.service.BrandConfigService;
import com.example.aema2ui.service.BrandValidationService;
import com.example.aema2ui.service.TelemetryService;
import com.example.aema2ui.service.aem.AemContentClient;
import com.example.aema2ui.service.aem.AemContentFragmentClient;
import com.example.aema2ui.service.aem.AemHttpClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Regression tests for AEM endpoints where an absent brand validation result
 * previously caused Map.of(...) to throw NullPointerException after the content
 * operation had already succeeded.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AemControllerTest {

    @Mock private AemHttpClient aemHttpClient;
    @Mock private AemConfig aemConfig;
    @Mock private AemContentClient aemContentClient;
    @Mock private AemContentFragmentClient contentFragmentClient;
    @Mock private AemIntegrationService aemIntegrationService;
    @Mock private AemComponentMappingService mappingService;
    @Mock private BrandConfigService brandConfigService;
    @Mock private BrandValidationService brandValidationService;
    @Mock private TelemetryService telemetryService;

    @InjectMocks private AemController controller;

    @Test
    void saveContentWithoutBrandValidationReturnsSuccess() {
        when(aemHttpClient.isConnected()).thenReturn(true);
        when(aemConfig.getAuthorUrl()).thenReturn("http://localhost:4502");
        when(aemContentClient.createPage(anyString(), anyString(), anyString(), anyMap()))
            .thenReturn("/content/aem-a2ui-test");

        ResponseEntity<Map<String, Object>> response = controller.saveContent(Map.of(
            "type", "page",
            "name", "aem-a2ui-test",
            "parentPath", "/content",
            "properties", Map.of("jcr:title", "A2UI Test")
        ));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("success", true);
        assertThat(response.getBody()).containsEntry("path", "/content/aem-a2ui-test");
        assertThat(response.getBody()).doesNotContainKey("validation");
    }

    @Test
    void updateContentWithoutBrandValidationReturnsSuccess() {
        when(aemHttpClient.isConnected()).thenReturn(true);

        ResponseEntity<Map<String, Object>> response = controller.updateContent(Map.of(
            "type", "page",
            "path", "/content/aem-a2ui-test",
            "properties", Map.of("jcr:title", "Updated")
        ));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("success", true);
        assertThat(response.getBody()).doesNotContainKey("validation");
    }

    @Test
    void applySuggestionWithoutBrandValidationReturnsSuccess() {
        when(aemHttpClient.isConnected()).thenReturn(true);
        when(brandConfigService.getActiveBrandConfig()).thenReturn(new BrandConfig());
        when(brandValidationService.validate(any(ContentSuggestion.class), any(BrandConfig.class)))
            .thenReturn(null);
        when(mappingService.mapSuggestion(any(ContentSuggestion.class), anyString()))
            .thenReturn(Map.of("jcr:title", "Applied"));
        when(aemIntegrationService.updateComponentProperties(anyString(), anyMap())).thenReturn(true);

        ContentSuggestion suggestion = new ContentSuggestion();
        suggestion.setTitle("Applied");
        suggestion.setComponentType("hero");

        AemController.ApplySuggestionRequest request = new AemController.ApplySuggestionRequest();
        request.setComponentPath("/content/aem-a2ui-test/jcr:content/root/hero");
        request.setComponentType("hero");
        request.setSuggestion(suggestion);

        ResponseEntity<Map<String, Object>> response = controller.applySuggestion(request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("success", true);
        assertThat(response.getBody()).doesNotContainKey("validation");
    }

    @Test
    void deployRejectsNonSitePathsBeforeWriting() {
        var draft = ContentSuggestion.builder().title("New draft").build();
        for (String parent : java.util.List.of("/apps/site", "/content/wknd/../dam", "/content/wknd/en?x=y")) {
            var response = controller.deployComponent(new AemController.DraftRequest(parent, draft));
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
        org.mockito.Mockito.verifyNoInteractions(aemContentClient);
    }

    @Test
    void deployNeverReportsSuccessForFailedVerification() {
        when(aemHttpClient.isConnected()).thenReturn(true);
        when(aemContentClient.createTeaserDraft(anyString(), anyMap())).thenThrow(new IllegalStateException());
        var draft = ContentSuggestion.builder().title("New draft").componentType("hero").build();
        var response = controller.deployComponent(new AemController.DraftRequest("/content/wknd/us/en", draft));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(response.getBody()).doesNotContainKey("success");
    }
}
