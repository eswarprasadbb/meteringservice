package com.aforo.metering.core.rules;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.remote.dto.RatePlanDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;

/**
 * “Volume” / “block” pricing (aka find-your-tier-then-multiply).
 * <p>
 * Example bands → 0-1 000 @ 0.020, 1 001-5 000 @ 0.015, 5 001+ @ 0.010.
 * If units = 2 800 you pay 2 800 × 0.015.
 *
 * Required context:
 *   • ctx.getUnits()              – amount consumed
 *   • ctx.attr("ratePlan")        – RatePlanDTO populated by PricingEngine
 *   • the DTO must have non-empty volumePricing[] list
 */
@Component
@Slf4j
public class VolumePricingRule implements PricingRule {

    @Override
    public RuleResult execute(TransactionContext ctx) {

        /* ------------------------------------------------------------------
         * 1. Validate inputs
         * ------------------------------------------------------------------ */
        if (ctx.getUnits() == null) {
            return RuleResult.error("units is required for VOLUME pricing");
        }

        RatePlanDTO plan = ctx.attr("ratePlan");
        if (plan == null || plan.getVolumePricing() == null || plan.getVolumePricing().isEmpty()) {
            return RuleResult.error("volumePricing block missing for ratePlan " + ctx.getRatePlanId());
        }

        /* ------------------------------------------------------------------
         * 2. Locate the band that *contains* the usage
         * ------------------------------------------------------------------ */
        BigDecimal units = ctx.getUnits();
        RatePlanDTO.VolumeDTO band = plan.getVolumePricing().stream()
            .sorted(Comparator.comparingInt(RatePlanDTO.VolumeDTO::getStartRange))
            .filter(v ->   units.intValueExact() >= v.getStartRange()
                        && (v.getEndRange() == null || units.intValueExact() <= v.getEndRange()))
            .findFirst()
            .orElse(null);

        if (band == null) {
            return RuleResult.error("no volume tier covers " + units + " units (ratePlan " + ctx.getRatePlanId() + ")");
        }

        /* ------------------------------------------------------------------
         * 3. Price = all units × tier rate
         * ------------------------------------------------------------------ */
        BigDecimal amount = band.getUnitPrice().multiply(units);

        log.debug("VolumePricing: units={} tier={}-{} rate={} → amount={} {}",
                  units,
                  band.getStartRange(),
                  band.getEndRange() == null ? "∞" : band.getEndRange(),
                  band.getUnitPrice(),
                  amount, plan.getCurrencyCode());

        return RuleResult.ok(amount, plan.getCurrencyCode());
    }
}
