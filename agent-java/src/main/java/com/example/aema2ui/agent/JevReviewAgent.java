package com.example.aema2ui.agent;

import com.embabel.agent.api.annotation.Action;
import com.embabel.agent.api.annotation.AchievesGoal;
import com.embabel.agent.api.annotation.Agent;
import com.example.aema2ui.model.ContentReview;
import com.example.aema2ui.model.ContentSuggestion;
import com.example.aema2ui.service.BrandConfigService;
import com.example.aema2ui.service.BrandValidationService;
import com.example.aema2ui.service.jev.JevDecisionService;
import org.springframework.stereotype.Component;

/** A bounded Embabel action usable independently of the generative LLM provider. */
@Component
@Agent(description = "Assess an AEM content draft and produce an advisory review route using Jev")
public class JevReviewAgent {
    private final BrandConfigService brands;
    private final BrandValidationService validation;
    private final JevDecisionService decisions;

    public JevReviewAgent(BrandConfigService brands, BrandValidationService validation, JevDecisionService decisions) {
        this.brands = brands;
        this.validation = validation;
        this.decisions = decisions;
    }

    @Action(description = "Assess draft tone and claims after deterministic brand checks")
    @AchievesGoal(description = "A typed content assessment with confidence and an advisory review route")
    public ContentReview review(ContentSuggestion draft) {
        var brand = brands.getActiveBrandConfig();
        return decisions.assess(draft, brand, validation.validate(draft, brand));
    }
}
