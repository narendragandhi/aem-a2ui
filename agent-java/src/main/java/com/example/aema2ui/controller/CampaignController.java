package com.example.aema2ui.controller;

import com.example.aema2ui.config.AemConfig;
import com.example.aema2ui.model.*;
import com.example.aema2ui.service.*;
import com.example.aema2ui.service.aem.AemContentClient;
import com.example.aema2ui.service.aem.AemHttpClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/campaigns")
@RequiredArgsConstructor
@Slf4j
public class CampaignController {
    private final LlmService llm;
    private final A2UIMessageBuilder builder;
    private final BrandConfigService brands;
    private final BrandValidationService validation;
    private final AemComponentMappingService mapping;
    private final AemContentClient pages;
    private final AemHttpClient author;
    private final AemConfig config;
    private final ReviewService reviews;

    public record Brief(String prompt) {}
    public record Copy(String title, String description) {}
    public record Plan(List<Copy> sections) {}
    public record Campaign(String parent, List<ContentSuggestion> sections) {}

    private static final String HOME = "/content/wknd/us/en";
    private static final List<String> DESTINATIONS = List.of(HOME + "/adventures.html", HOME + "/magazine.html", HOME + ".html");
    private static final List<String> LABELS = List.of("Explore adventures", "Read the magazine", "Visit WKND");

    @PostMapping("/generate")
    public ResponseEntity<?> generate(@RequestBody Brief brief) {
        if (blank(brief.prompt()) || brief.prompt().length() > 1500) return bad("Enter a brief of up to 1,500 characters.");
        if (!llm.isEnabled()) return bad("Enable a language model to generate a campaign.");
        String prompt = """
            Write an English WKND outdoor campaign for the brief below. Speak to the reader directly.
            Return an object with one key "sections", an ordered array of 3 to 5 objects.
            Each object has ONLY "title" (short, vivid headline) and "description" (one or two sentences).
            Begin with a hero invitation, then specific editorial ideas, and finish with a trip-planning invitation.
            Avoid guarantees, prices, superlatives, invented logistics, markup and numbered headings.
            Example shape: {"sections":[{"title":"Follow the ridge","description":"Walk above the treeline."}]}
            Brief:
            """ + brief.prompt();
        try {
            Plan plan = llm.generateObject(prompt, Plan.class);
            if (plan != null && plan.sections() != null && plan.sections().size() >= 3 && plan.sections().size() <= 5
                    && plan.sections().stream().allMatch(c -> c != null && !blank(c.title()) && !blank(c.description()))) {
                List<Object> surfaces = new ArrayList<>();
                for (int i = 0; i < plan.sections().size(); i++) {
                    surfaces.add(surface(plan.sections().get(i), i, plan.sections().size()));
                }
                return ResponseEntity.ok(Map.of("surfaces", surfaces, "source", "llm"));
            }
        } catch (RuntimeException ex) {
            log.warn("Campaign generation failed: {}", ex.getClass().getSimpleName());
        }
        return ResponseEntity.status(502).body(Map.of("error", "No usable campaign returned. Try a more specific brief."));
    }

    private Object surface(Copy copy, int index, int count) {
        String id = "section-" + index;
        int target = index == 0 ? 0 : index == count - 1 ? 2 : 1;
        String role = index == 0 ? "Hero" : index == count - 1 ? "Invitation" : "Story";
        List<Map<String, Object>> nodes = new ArrayList<>();
        List<String> fields = new ArrayList<>(List.of("title", "description", "cta"));
        if (index == 0) {
            fields.add(0, "subtitle");
            nodes.add(builder.textField("subtitle", "Eyebrow", "/suggestion/subtitle", null));
        }
        nodes.add(builder.column("root", fields));
        nodes.add(builder.textField("title", "Headline", "/suggestion/title", null));
        nodes.add(builder.textField("description", "Body", "/suggestion/description", 4));
        nodes.add(builder.textField("cta", "Link label", "/suggestion/ctaText", null));
        return Map.of("role", role, "destination", DESTINATIONS.get(target), "messages", List.of(
            builder.beginRendering(id, "root"), builder.surfaceUpdate(id, nodes),
            builder.dataModelUpdate(id, "suggestion", List.of(
                builder.dataString("title", copy.title()), builder.dataString("description", copy.description()),
                builder.dataString("subtitle", index == 0 ? "WKND Adventures" : ""),
                builder.dataString("ctaText", LABELS.get(target))))));
    }

    private BrandConfig profile() {
        return brands.getBrandConfig("wknd").orElseGet(() -> {
            BrandConfig brand = new BrandConfig();
            brand.setName("WKND demo");
            var voice = new BrandConfig.Voice();
            voice.setAvoid(List.of("guaranteed", "risk-free", "number one", "best ever"));
            brand.setVoice(voice);
            var examples = new BrandConfig.Examples();
            examples.setCtaPhrases(LABELS);
            brand.setExamples(examples);
            return brand;
        });
    }

    @PostMapping("/check")
    public ResponseEntity<?> check(@RequestBody Campaign campaign) {
        return process(campaign, false);
    }

    @PostMapping("/submit")
    public ResponseEntity<?> submit(@RequestBody Campaign campaign) {
        return process(campaign, true);
    }

    private ResponseEntity<?> process(Campaign campaign, boolean submit) {
        if (campaign.parent() == null || !campaign.parent().matches("/content/wknd/[a-zA-Z0-9_-]+(?:/[a-zA-Z0-9_-]+)+")
                || campaign.sections() == null || campaign.sections().size() < 3 || campaign.sections().size() > 5) {
            return bad("Choose a WKND site parent and three to five sections.");
        }
        if (!author.isConnected()) return bad("Connect to AEM Author to validate DAM assets.");
        BrandConfig brand = profile();
        List<BrandValidationResult> checks = new ArrayList<>();
        List<Map<String, Object>> components = new ArrayList<>();
        for (ContentSuggestion item : campaign.sections()) {
            if (item == null || blank(item.getTitle()) || blank(item.getDescription()) || blank(item.getCtaText())
                    || blank(item.getCtaUrl()) || !DESTINATIONS.contains(item.getCtaUrl())) return bad("Complete every headline, body and link.");
            String path = item.getImageUrl();
            if (path == null || !path.matches("(?i)/content/dam/wknd(?:-shared)?/(?:[a-z0-9_-]+/)*[a-z0-9_.-]+[.](jpeg|jpg|png|webp)")
                    || path.contains("..")) return bad("Select a WKND image for every section.");
            try {
                if (!"dam:Asset".equals(author.get(path + ".json").path("jcr:primaryType").asText())) return bad("Asset unavailable: " + path);
            } catch (RuntimeException ex) {
                return bad("Cannot verify asset: " + path);
            }
            checks.add(validation.validate(item, brand));
            components.add(mapping.mapSuggestion(item, "teaser"));
        }
        boolean ok = checks.stream().noneMatch(BrandValidationResult::hasErrors);
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("brand", brand.getName());
        report.put("checks", checks);
        report.put("passed", ok);
        if (!submit) return ResponseEntity.ok(report);
        if (!ok) return ResponseEntity.unprocessableEntity().body(report);

        String page;
        try {
            page = pages.createTeaserPage(campaign.parent(), components);
        } catch (RuntimeException ex) {
            log.warn("Campaign verification failed", ex);
            return ResponseEntity.status(502).body(Map.of("error", "Could not verify the campaign. Check Author before retrying."));
        }
        report.put("path", page);
        report.put("editor", config.getAuthorUrl() + "/editor.html" + page + ".html");
        report.put("preview", config.getAuthorUrl() + page + ".html?wcmmode=disabled");
        try {
            ContentSuggestion summary = ContentSuggestion.builder().id(page).componentType("campaign")
                .title(campaign.sections().get(0).getTitle()).ctaUrl(page + ".html")
                .description(campaign.sections().stream().map(c -> c.getTitle() + "\n" + c.getDescription()
                    + "\n" + c.getImageUrl() + "\n" + c.getCtaText() + " → " + c.getCtaUrl())
                    .collect(java.util.stream.Collectors.joining("\n\n"))).build();
            var reviewer = Reviewer.builder().id("wknd-editor").name("WKND editor").role(Reviewer.ReviewerRole.APPROVER).build();
            Review review = reviews.createReview(page, summary, List.of(reviewer), "Campaign studio");
            report.put("review", review);
            return ResponseEntity.ok(report);
        } catch (RuntimeException ex) {
            report.put("error", "Author draft saved, but review creation failed. Open the draft before retrying.");
            return ResponseEntity.status(502).body(report);
        }
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static ResponseEntity<?> bad(String error) { return ResponseEntity.badRequest().body(Map.of("error", error)); }
}
