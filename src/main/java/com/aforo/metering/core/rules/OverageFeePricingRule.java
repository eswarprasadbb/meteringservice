package com.aforo.metering.core.rules;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.remote.dto.RatePlanDTO;
import com.aforo.metering.remote.dto.RatePlanDTO.OverageChargeDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Apply when usage exceeds an included limit (usually attached to a flat-fee plan).
 * Expects TransactionContext.units = *overage* units (NOT the total usage).
 */
@Component
@Slf4j
public class OverageFeePricingRule implements PricingRule {

    @SuppressWarnings("null")
    @Override
    public RuleResult execute(TransactionContext ctx) {

        BigDecimal overUnits = ctx.getUnits();
        if (overUnits == null || overUnits.signum() <= 0) {
            return RuleResult.ok(BigDecimal.ZERO, null);        // nothing to bill
        }

        RatePlanDTO plan = ctx.attr("ratePlan");
        OverageChargeDTO oc = (plan != null && plan.getOverageCharges() != null
                               && !plan.getOverageCharges().isEmpty())
                              ? plan.getOverageCharges().get(0) // assume single scheme
                              : null;

        if (oc == null) {
            return RuleResult.error("No overageCharges block on ratePlan " + ctx.getRatePlanId());
        }

        int grace = oc.getGraceBuffer() != null ? oc.getGraceBuffer() : 0;
        BigDecimal billableUnits = overUnits.subtract(BigDecimal.valueOf(grace));
        if (billableUnits.signum() <= 0) {
            return RuleResult.ok(BigDecimal.ZERO, plan.getCurrencyCode());
        }

        BigDecimal amount = billableUnits
                .multiply(oc.getOverageUnitRate())
                .setScale(4, RoundingMode.HALF_UP);

        log.debug("OverageFee: overUnits={}, grace={}, rate={} → amount={}",
                  overUnits, grace, oc.getOverageUnitRate(), amount);

        return RuleResult.ok(amount, plan.getCurrencyCode());
    }
}
