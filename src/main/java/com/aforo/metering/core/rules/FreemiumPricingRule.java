package com.aforo.metering.core.rules;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.remote.dto.RatePlanDTO;
import com.aforo.metering.remote.dto.RatePlanDTO.FreemiumDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Bills *zero* unless usage exceeds the free-units allocation.
 * For free-trial just always returns 0 (different logic sits in subscription / entitlement).
 */
@Component
@Slf4j
public class FreemiumPricingRule implements PricingRule {

    @SuppressWarnings("null")
    @Override
    public RuleResult execute(TransactionContext ctx) {

        RatePlanDTO plan = ctx.attr("ratePlan");
        FreemiumDTO free = plan == null ? null : plan.getFreemium();
        if (free == null) {
            return RuleResult.error("freemium block missing on ratePlan " + ctx.getRatePlanId());
        }

        if ("TRIAL".equalsIgnoreCase(free.getFreemiumType())) {
            return RuleResult.ok(BigDecimal.ZERO, plan.getCurrencyCode());   // time-boxed elsewhere
        }

        // FREE_UNITS path
        BigDecimal units = ctx.getUnits() == null ? BigDecimal.ZERO : ctx.getUnits();
        int allowance = free.getFreeUnits() != null ? free.getFreeUnits() : 0;

        if (units.intValue() <= allowance) {
            return RuleResult.ok(BigDecimal.ZERO, plan.getCurrencyCode());
        }

        return RuleResult.error("Freemium overage reached – route to OverageFeePricingRule");
    }
}
