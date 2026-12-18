package com.example.aema2ui.service.aem;

import com.example.aema2ui.config.AemConfig;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.UUID;

/**
 * Client for AEM Content operations.
 * Supports creating pages, content fragments, and managing content.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AemContentClient {

    private final AemHttpClient httpClient;
    private final AemConfig config;

    /**
     * Create a new page in AEM
     *
     * @param parentPath Parent path (e.g., /content/aem-demo)
     * @param pageName   Page name (will be slugified)
     * @param template   Template path
     * @param properties Page properties
     * @return The created page path
     */
    public String createPage(String parentPath, String pageName, String template, Map<String, Object> properties) {
        if (!httpClient.isConnected()) {
            throw new IllegalStateException("AEM not connected");
        }

        try {
            String safeName = slugify(pageName);
            String pagePath = parentPath + "/" + safeName;

            // Create page using Sling POST servlet
            Map<String, String> formData = new LinkedHashMap<>();
            formData.put("./jcr:primaryType", "cq:Page");
            formData.put("./jcr:content/jcr:primaryType", "cq:PageContent");
            formData.put("./jcr:content/jcr:title", pageName);
            formData.put("./jcr:content/cq:template", template);
            formData.put("./jcr:content/sling:resourceType", "aem-demo/components/page");

            // Add custom properties
            if (properties != null) {
                properties.forEach((key, value) -> {
                    if (value != null) {
                        formData.put("./jcr:content/" + key, value.toString());
                    }
                });
            }

            httpClient.postForm(pagePath, formData);

            // Sling can create the cq:Page node but skip jcr:content when the
            // template path is invalid; verify before reporting success.
            JsonNode content = httpClient.get(pagePath + "/jcr:content.json");
            if (content == null || content.isMissingNode()) {
                throw new IllegalStateException("Page content node was not created at " + pagePath + "/jcr:content");
            }

            log.info("Created page: {}", pagePath);

            return pagePath;
        } catch (Exception e) {
            log.error("Failed to create page: {}/{}", parentPath, pageName, e);
            throw new RuntimeException("Failed to create page: " + e.getMessage(), e);
        }
    }

    public String createTeaserDraft(String parent, Map<String, Object> mapped) {
        return createTeaserPage(parent, List.of(mapped));
    }

    /** Build one page in a single Sling request, then verify every authored component. */
    public String createTeaserPage(String parent, List<Map<String, Object>> sections) {
        String template = "/conf/wknd/settings/wcm/templates/landing-page-template";
        if (!"cq:Page".equals(httpClient.get(parent + ".json").path("jcr:primaryType").asText())
                || !"cq:Template".equals(httpClient.get(template + ".json").path("jcr:primaryType").asText())
                || !"cq:Component".equals(httpClient.get("/apps/wknd/components/teaser.json").path("jcr:primaryType").asText())) {
            throw new IllegalArgumentException("Missing WKND page, template or teaser");
        }
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("sling:resourceType", "wknd/components/page");
        props.put("jcr:title", sections.get(0).get("jcr:title"));
        for (String container : java.util.List.of("root/", "root/container/")) {
            props.put(container + "jcr:primaryType", "nt:unstructured");
            props.put(container + "sling:resourceType", "wknd/components/container");
            props.put(container + "layout", "responsiveGrid");
        }
        Map<String, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (int i = 0; i < sections.size(); i++) {
            String node = "root/container/teaser" + (i == 0 ? "" : "_" + i);
            Map<String, Object> teaser = teaserProperties(sections.get(i));
            nodes.put(node, teaser);
            if (teaser.containsKey("actionsEnabled")) {
                String actions = node + "/actions/";
                props.put(actions + "jcr:primaryType", "nt:unstructured");
                props.put(actions + "item0/jcr:primaryType", "nt:unstructured");
                props.put(actions + "item0/link", teaser.get("linkURL"));
                props.put(actions + "item0/text", teaser.get("linkText"));
            }
            teaser.forEach((key, value) -> props.put(node + "/" + key, value));
        }
        String page = createPage(parent, "a2ui-" + UUID.randomUUID(), template, props);
        nodes.forEach((node, teaser) -> verifyTeaser(page, node, teaser));
        return page;
    }

    private Map<String, Object> teaserProperties(Map<String, Object> mapped) {
        Map<String, Object> teaser = new HashMap<>(mapped);
        teaser.put("jcr:primaryType", "nt:unstructured");
        teaser.put("sling:resourceType", "wknd/components/teaser");
        teaser.put("titleFromPage", "false");
        teaser.put("descriptionFromPage", "false");
        if (mapped.containsKey("subtitle")) teaser.put("pretitle", mapped.get("subtitle"));
        if (!String.valueOf(mapped.get("fileReference")).startsWith("/content/dam/")) teaser.remove("fileReference");
        String link = String.valueOf(mapped.get("linkURL"));
        if (!link.matches("(?:https?://|/(?!/))[^\\s]+")) teaser.remove("linkURL");
        boolean hasAction = teaser.containsKey("linkURL") && teaser.containsKey("linkText");
        if (hasAction) {
            teaser.put("actionsEnabled", "true");
        }
        return teaser;
    }

    private void verifyTeaser(String page, String node, Map<String, Object> teaser) {
        JsonNode saved = httpClient.get(page + "/jcr:content/" + node + ".json");
        for (var entry : teaser.entrySet()) {
            if (!entry.getValue().equals(saved.path(entry.getKey()).asText())) {
                throw new IllegalStateException("Draft read-back mismatch for " + entry.getKey() + " at " + page);
            }
        }
        if (teaser.containsKey("actionsEnabled")) {
            JsonNode action = httpClient.get(page + "/jcr:content/" + node + "/actions/item0.json");
            if (!teaser.get("linkURL").equals(action.path("link").asText()) || !teaser.get("linkText").equals(action.path("text").asText())) {
                throw new IllegalStateException("Draft action mismatch at " + page);
            }
        }
    }

    /**
     * Create a content fragment in AEM DAM
     *
     * @param folderPath Folder path in DAM
     * @param name       Fragment name
     * @param modelPath  Content Fragment Model path
     * @param content    Fragment content/elements
     * @return The created fragment path
     */
    public String createContentFragment(String folderPath, String name, String modelPath, Map<String, Object> content) {
        if (!httpClient.isConnected()) {
            throw new IllegalStateException("AEM not connected");
        }

        try {
            String safeName = slugify(name);
            String fragmentPath = folderPath + "/" + safeName;

            // Ensure folder exists
            ensureFolderExists(folderPath);

            // Create content fragment via Assets HTTP API
            Map<String, String> formData = new HashMap<>();
            formData.put("./jcr:primaryType", "dam:Asset");
            formData.put("./jcr:content/jcr:primaryType", "dam:AssetContent");
            formData.put("./jcr:content/data/cq:model", modelPath);
            formData.put("./jcr:content/data/jcr:primaryType", "nt:unstructured");

            // Map content to fragment elements
            if (content != null) {
                content.forEach((key, value) -> {
                    if (value != null) {
                        formData.put("./jcr:content/data/master/" + key, value.toString());
                    }
                });
            }

            // Add metadata
            formData.put("./jcr:content/metadata/dc:title", name);
            formData.put("./jcr:content/metadata/generatedAt", Instant.now().toString());
            formData.put("./jcr:content/metadata/generatedBy", "aem-a2ui-demo");

            httpClient.postForm(fragmentPath, formData);
            log.info("Created content fragment: {}", fragmentPath);

            return fragmentPath;
        } catch (Exception e) {
            log.error("Failed to create content fragment: {}/{}", folderPath, name, e);
            throw new RuntimeException("Failed to create content fragment: " + e.getMessage(), e);
        }
    }

    /**
     * Get content from AEM as a Map
     */
    public Map<String, Object> getContent(String path) {
        if (!httpClient.isConnected()) {
            throw new IllegalStateException("AEM not connected");
        }

        try {
            return httpClient.getAsMap(path + ".json");
        } catch (Exception e) {
            log.error("Failed to get content: {}", path, e);
            throw new RuntimeException("Failed to get content: " + e.getMessage(), e);
        }
    }

    /**
     * Update existing content
     */
    public void updateContent(String path, Map<String, Object> properties) {
        if (!httpClient.isConnected()) {
            throw new IllegalStateException("AEM not connected");
        }

        try {
            Map<String, String> formData = new HashMap<>();
            properties.forEach((key, value) -> {
                if (value != null) {
                    formData.put("./" + key, value.toString());
                }
            });

            httpClient.postForm(path, formData);
            log.info("Updated content: {}", path);
        } catch (Exception e) {
            log.error("Failed to update content: {}", path, e);
            throw new RuntimeException("Failed to update content: " + e.getMessage(), e);
        }
    }

    /**
     * Delete content from AEM
     */
    public void deleteContent(String path) {
        if (!httpClient.isConnected()) {
            throw new IllegalStateException("AEM not connected");
        }

        try {
            Map<String, String> formData = new HashMap<>();
            formData.put(":operation", "delete");

            httpClient.postForm(path, formData);
            log.info("Deleted content: {}", path);
        } catch (Exception e) {
            log.error("Failed to delete content: {}", path, e);
            throw new RuntimeException("Failed to delete content: " + e.getMessage(), e);
        }
    }

    /**
     * Ensure a folder exists in DAM, creating if necessary
     */
    private void ensureFolderExists(String folderPath) {
        try {
            // Check if folder exists
            httpClient.get(folderPath + ".json");
        } catch (Exception e) {
            // Folder doesn't exist, create it
            try {
                Map<String, String> formData = new HashMap<>();
                formData.put("./jcr:primaryType", "sling:OrderedFolder");
                formData.put("./jcr:content/jcr:primaryType", "nt:unstructured");

                httpClient.postForm(folderPath, formData);
                log.info("Created folder: {}", folderPath);
            } catch (Exception createError) {
                log.warn("Could not create folder: {}", folderPath);
            }
        }
    }

    /**
     * Convert a name to a URL-safe slug
     */
    private String slugify(String input) {
        if (input == null || input.isEmpty()) {
            return "content-" + UUID.randomUUID().toString().substring(0, 8);
        }

        return input.toLowerCase()
                .replaceAll("[^a-z0-9\\-]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
    }
}
