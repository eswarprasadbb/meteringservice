package com.aforo.metering.service;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.dto.PriceCalculationRequest;
import com.aforo.metering.remote.RatePlanWebClient;
import com.aforo.metering.remote.dto.RatePlanDTO;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Central orchestrator – finds the right PricingRule, pulls the Rate-Plan
 * from product-rateplan-service, runs the rule, returns a RuleResult.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PricingEngineService {

    /** All rule beans auto-wired by Spring */
    private final List<PricingRule> pricingRules;

    /** REST client to product-rateplan-service */
    private final RatePlanWebClient ratePlanClient;

    /** map "FLAT_RATE" → rule bean instance */
    private final Map<String, PricingRule> ruleRegistry = new HashMap<>();

    @PostConstruct
    void init() {
        for (PricingRule rule : pricingRules) {
            String simple = rule.getClass().getSimpleName();          // e.g. FlatRatePricingRule
            String key = simple
                    .replace("PricingRule", "")                       // FlatRate
                    .replaceAll("([a-z])([A-Z])", "$1_$2")            // Flat_Rate
                    .toUpperCase();                                   // FLAT_RATE
            ruleRegistry.put(key, rule);
            // Also register alias without underscores to support values like "FLATFEE"
            ruleRegistry.put(key.replace("_", ""), rule);
            // Also register key + _PRICING to cover VOLUME_PRICING etc.
            ruleRegistry.put(key + "_PRICING", rule);
        }
    }

    public RuleResult calculatePrice(PriceCalculationRequest req) {
        log.debug("📥 Incoming price calculation request: {}", req);

        /* 1) fetch Rate-Plan from remote service */
        log.debug("🔎 Fetching ratePlan {}", req.getRatePlanId());
        RatePlanDTO rp = ratePlanClient.getRatePlanById(req.getRatePlanId());
        if (rp == null) {
            log.warn("❌ ratePlan {} not found", req.getRatePlanId());
            return RuleResult.error("Unknown ratePlanId " + req.getRatePlanId());
        }

        /* 2) choose rule implementation */
        PricingRule rule = ruleRegistry.get(req.getRuleType().toUpperCase());
        log.debug("⚖️  Selected rule implementation: {}", rule != null ? rule.getClass().getSimpleName() : "NONE");
        if (rule == null) {
            return RuleResult.error("Unsupported ruleType " + req.getRuleType());
        }

        /* 3) map request → TransactionContext */
               TransactionContext ctx = TransactionContext.builder()
                .customerId(req.getCustomerId())
                .productId(req.getProductId())
                .ratePlanId(req.getRatePlanId()) // keep id field
                .ruleType(req.getRuleType())
                .units(req.getUnits())
                .unitType(req.getUnitType())
                .transactionTime(req.getTransactionTime())
                // additional parameters stored later
                .build()
                .attribute("ratePlan", rp)
                .attribute("additionalParams", req.getAdditionalParameters());

        log.debug("🛠️  Building transaction context: {}", ctx);
        /* 4) execute rule */
        RuleResult result = rule.execute(ctx);
        log.debug("✅ Rule result: {}", result);
        return result;
    }
}
