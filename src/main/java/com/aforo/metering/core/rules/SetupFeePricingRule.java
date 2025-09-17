package com.aforo.metering.core.rules;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.remote.dto.RatePlanDTO;
import com.aforo.metering.remote.dto.RatePlanDTO.SetupFeeDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * One-off or first-invoice setup fee.
 * Simply returns the configured amount; caller decides *when* to invoke this rule.
 */
@Component
@Slf4j
public class SetupFeePricingRule implements PricingRule {

    @SuppressWarnings("null")
    @Override
    public RuleResult execute(TransactionContext ctx) {

        RatePlanDTO plan = ctx.attr("ratePlan");
        SetupFeeDTO sf = plan == null ? null : plan.getSetupFee();
        if (sf == null) {
            return RuleResult.error("setupFee block missing on ratePlan " + ctx.getRatePlanId());
        }

        BigDecimal fee = sf.getSetupFee();
        log.debug("SetupFee: ratePlan={} fee={} {}", ctx.getRatePlanId(), fee, plan.getCurrencyCode());
        return RuleResult.ok(fee, plan.getCurrencyCode());
    }
}
