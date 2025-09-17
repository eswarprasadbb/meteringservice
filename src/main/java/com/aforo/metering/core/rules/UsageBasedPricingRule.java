package com.aforo.metering.core.rules;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.remote.dto.RatePlanDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * “Pay-as-you-go” — each unit is priced at the same rate.
 * Expects a RatePlanDto in ctx.attr("ratePlan") that contains perUnitAmount.
 */
@Component
@Slf4j
public class UsageBasedPricingRule implements PricingRule {

    @Override
    public RuleResult execute(TransactionContext ctx) {

        /* ---- sanity checks ------------------------------------------------ */
        if (ctx.getUnits() == null) {
            return RuleResult.error("units is required for USAGE_BASED pricing");
        }

        RatePlanDTO plan = ctx.attr("ratePlan");
        if (plan == null || plan.getUsageBased() == null || plan.getUsageBased().getPerUnitAmount() == null) {
            return RuleResult.error("perUnitAmount missing for ratePlan " + ctx.getRatePlanId());
        }

        /* ---- maths -------------------------------------------------------- */
        BigDecimal amount = plan.getUsageBased().getPerUnitAmount()
                                .multiply(ctx.getUnits());

        log.debug("UsageBased amount={} {}  (units={} rate={})",
                  amount, plan.getCurrencyCode(),
                  ctx.getUnits(), plan.getUsageBased().getPerUnitAmount());

        return RuleResult.ok(amount, plan.getCurrencyCode());
    }
}
