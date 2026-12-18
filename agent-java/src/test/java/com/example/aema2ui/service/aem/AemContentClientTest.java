package com.example.aema2ui.service.aem;

import com.example.aema2ui.config.AemConfig;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AemContentClientTest {

    @Mock private AemHttpClient httpClient;
    @Mock private AemConfig config;
    @InjectMocks private AemContentClient client;

    @Test
    void createPageVerifiesContentNodeAndReturnsPath() {
        when(httpClient.isConnected()).thenReturn(true);
        when(httpClient.get("/content/test-page/jcr:content.json"))
            .thenReturn(JsonNodeFactory.instance.objectNode());

        String path = client.createPage("/content", "test-page",
            "/conf/wknd/settings/wcm/templates/content-page-template",
            Map.of("jcr:title", "Test"));

        assertThat(path).isEqualTo("/content/test-page");
        verify(httpClient).postForm(anyString(), anyMap());
    }

    @Test
    void createPageFailsWhenContentNodeMissing() {
        when(httpClient.isConnected()).thenReturn(true);
        when(httpClient.get("/content/broken-page/jcr:content.json"))
            .thenThrow(new RuntimeException("404 Not Found"));

        assertThatThrownBy(() -> client.createPage("/content", "broken-page",
            "/invalid/template", Map.of()))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Failed to create page");
    }

    @Test
    void rejectsDraftWhenOnlyPageWasSaved() {
        when(httpClient.isConnected()).thenReturn(true);
        when(httpClient.get(anyString())).thenAnswer(call -> {
            String path = call.getArgument(0);
            String type = path.startsWith("/conf/") ? "cq:Template" :
                path.startsWith("/apps/") ? "cq:Component" : "cq:Page";
            return JsonNodeFactory.instance.objectNode().put("jcr:primaryType", type);
        });
        assertThatThrownBy(() -> client.createTeaserDraft("/content/wknd/us/en", Map.of("jcr:title", "Hiking")))
            .hasMessageContaining("Draft read-back mismatch");
        verify(httpClient).postForm(anyString(), anyMap());
    }
}
