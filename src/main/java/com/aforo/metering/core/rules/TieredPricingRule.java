package com.aforo.metering.core.rules;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.remote.dto.RatePlanDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * Tiered (a.k.a. graduated, waterfall) pricing.
 *
 * Example tiers
 *  ┌────────┬──────────┬─────────┐
 *  │ Range  │ Rate ($) │ Units   │
 *  ├────────┼──────────┼─────────┤
 *  │ 0–1000 │ 0.020    │ 1000    │
 *  │1001–5k │ 0.015    │ 4000    │
 *  │5k+     │ 0.010    │ 1800    │
 *  └────────┴──────────┴─────────┘
 *  If usage = 6 800 ⇒ cost = 1000×0.020 + 4000×0.015 + 1800×0.010.
 *
 * Required context:
 *   • ctx.getUnits()              – amount consumed
 *   • ctx.attr("ratePlan")        – RatePlanDTO fetched by PricingEngine
 *   • the DTO must contain tieredPricing[]
 */
@Component
@Slf4j
public class TieredPricingRule implements PricingRule {

    @SuppressWarnings("null")
    @Override
    public RuleResult execute(TransactionContext ctx) {

        /* ------------------------------------------------------------------
         * 1. Basic validation
         * ------------------------------------------------------------------ */
        if (ctx.getUnits() == null) {
            return RuleResult.error("units is required for TIERED pricing");
        }

        RatePlanDTO plan = ctx.attr("ratePlan");
        List<RatePlanDTO.TieredDTO> tiers = plan == null ? null : plan.getTieredPricing();
        if (tiers == null || tiers.isEmpty()) {
            return RuleResult.error("tieredPricing block missing for ratePlan " + ctx.getRatePlanId());
        }

        /* ------------------------------------------------------------------
         * 2. Sort tiers by startRange just to be safe
         * ------------------------------------------------------------------ */
        tiers.sort(Comparator.comparingInt(RatePlanDTO.TieredDTO::getStartRange));

        BigDecimal unitsRemaining = ctx.getUnits();
        BigDecimal total = BigDecimal.ZERO;

        /* ------------------------------------------------------------------
         * 3. Walk through tiers, allocating usage per band
         * ------------------------------------------------------------------ */
        for (RatePlanDTO.TieredDTO tier : tiers) {
            if (unitsRemaining.compareTo(BigDecimal.ZERO) <= 0) break;          // nothing left

            int bandStart = tier.getStartRange();
            Integer bandEndNullable = tier.getEndRange();
            int bandEnd   = bandEndNullable == null ? Integer.MAX_VALUE : bandEndNullable;

            int bandSize  = bandEnd - bandStart + 1;

            // How many units fall inside this band?
            BigDecimal unitsInBand = unitsRemaining.min(BigDecimal.valueOf(bandSize));

            BigDecimal cost = unitsInBand.multiply(tier.getUnitPrice());
            total = total.add(cost);

            if (log.isDebugEnabled()) {
                log.debug("TieredPricing: band {}–{} rate={} units={} cost={}",
                           bandStart,
                           bandEndNullable == null ? "∞" : bandEnd,
                           tier.getUnitPrice(),
                           unitsInBand,
                           cost);
            }
            unitsRemaining = unitsRemaining.subtract(unitsInBand);
        }

        /* ------------------------------------------------------------------
         * 4. If units still remain, no tier covered them → error
         * ------------------------------------------------------------------ */
        if (unitsRemaining.compareTo(BigDecimal.ZERO) > 0) {
            return RuleResult.error("usage exceeds highest tier (remaining " + unitsRemaining + " units)");
        }

        return RuleResult.ok(total, plan.getCurrencyCode());
    }
}
