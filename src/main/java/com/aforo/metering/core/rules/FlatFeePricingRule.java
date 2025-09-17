package com.aforo.metering.core.rules;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.remote.dto.RatePlanDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * FLAT_FEE = single charge per billing cycle.
 *
 * Required context:
 *   • ctx.attr("ratePlan") must contain a non-null flatFee block.
 *   • ctx.getUnits() is optional (the fee does not depend on it).
 *
 * If you need “flat fee + overage after N units”, pair this rule with
 * OveragePricingRule; FlatFee just returns the base fee.
 */
@Component
@Slf4j
public class FlatFeePricingRule implements PricingRule {

    @SuppressWarnings("null")
    @Override
    public RuleResult execute(TransactionContext ctx) {

        RatePlanDTO plan = ctx.attr("ratePlan");
        RatePlanDTO.FlatFeeDTO block =
                plan == null ? null : plan.getFlatFee();

        if (block == null) {
            return RuleResult.error("flatFee block missing for ratePlan "
                                     + ctx.getRatePlanId());
        }

        BigDecimal amount = block.getAmount();
        if (amount == null) {
            return RuleResult.error("flatFee.amount is null for ratePlan "
                                     + ctx.getRatePlanId());
        }

        log.debug("FlatFee: ratePlan={} amount={} {}",
                  ctx.getRatePlanId(), amount, plan.getCurrencyCode());

        return RuleResult.ok(amount, plan.getCurrencyCode());
    }
}
