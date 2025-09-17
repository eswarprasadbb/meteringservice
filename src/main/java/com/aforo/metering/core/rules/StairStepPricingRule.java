package com.aforo.metering.core.rules;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.remote.dto.RatePlanDTO;
import com.aforo.metering.remote.dto.RatePlanDTO.StairStepDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

/**
 * STAIR_STEP = “bucket” pricing:
 * ────────────────────────────────────────────────────────────────────────
 *   1. Locate the first step whose range includes the usage.
 *   2. Charge that step’s flat monthlyCharge – no per-unit math.
 * ────────────────────────────────────────────────────────────────────────
 * Think: SaaS seat bundles (1-5 users = $29, 6-15 = $99, …).
 */
@Component
@Slf4j
public class StairStepPricingRule implements PricingRule {

    @SuppressWarnings("null")
    @Override
    public RuleResult execute(TransactionContext ctx) {

        BigDecimal unitsBD = ctx.getUnits();
        if (unitsBD == null) {
            return RuleResult.error("units is required for STAIR_STEP pricing");
        }
        long units = unitsBD.longValueExact();   // expecting whole-unit usage

        RatePlanDTO plan = ctx.attr("ratePlan");
        List<StairStepDTO> steps = plan == null ? null : plan.getStairStepPricing();
        if (steps == null || steps.isEmpty()) {
            return RuleResult.error("stairStepPricing steps missing for ratePlan "
                                    + ctx.getRatePlanId());
        }

        // deterministic processing
        steps.sort(Comparator.comparingInt(StairStepDTO::getUsageThresholdStart));

        StairStepDTO applicable = null;
        for (StairStepDTO s : steps) {
            long start = s.getUsageThresholdStart();
            long end   = s.getUsageThresholdEnd() != null
                         ? s.getUsageThresholdEnd()
                         : Long.MAX_VALUE;

            if (units >= start && units <= end) {
                applicable = s;
                break;
            }
        }

        if (applicable == null) {
            return RuleResult.error("usage " + units + " exceeds highest stair for ratePlan "
                                    + ctx.getRatePlanId());
        }

        BigDecimal charge = applicable.getMonthlyCharge()
                                      .setScale(4, RoundingMode.HALF_UP);

        log.debug("StairStep: [{}-{}] bucket → charge = {} {}",
                  applicable.getUsageThresholdStart(),
                  applicable.getUsageThresholdEnd() == null ? "∞"
                                                            : applicable.getUsageThresholdEnd(),
                  charge,
                  plan.getCurrencyCode());

        return RuleResult.ok(charge, plan.getCurrencyCode());
    }
}
