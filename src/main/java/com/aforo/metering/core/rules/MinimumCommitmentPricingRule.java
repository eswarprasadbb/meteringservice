package com.aforo.metering.core.rules;

import com.aforo.metering.core.PricingRule;
import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.core.model.TransactionContext;
import com.aforo.metering.remote.dto.RatePlanDTO;
import com.aforo.metering.remote.dto.RatePlanDTO.MinimumCommitmentDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Ensures the customer is billed at least the contracted minimum.
 * Assumes another rule already produced "baseAmount" stored in ctx.attr("baseAmount").
 */
@Component
@Slf4j
public class MinimumCommitmentPricingRule implements PricingRule {

    @SuppressWarnings("null")
    @Override
    public RuleResult execute(TransactionContext ctx) {

        RatePlanDTO plan = ctx.attr("ratePlan");
        MinimumCommitmentDTO mc = plan == null ? null : plan.getMinimumCommitment();
        if (mc == null) {
            return RuleResult.error("minimumCommitment block missing on ratePlan "
                                    + ctx.getRatePlanId());
        }

        BigDecimal base = ctx.attr("baseAmount");        // put there by earlier rule
        if (base == null) {
            return RuleResult.error("baseAmount not supplied to MinimumCommitmentRule");
        }

        BigDecimal minCharge = BigDecimal.valueOf(mc.getMinimumCharge())
                                          .setScale(4, RoundingMode.HALF_UP);

        BigDecimal finalAmt = base.compareTo(minCharge) < 0 ? minCharge : base;

        log.debug("MinCommit: base={}  min={}  → final={}", base, minCharge, finalAmt);

        return RuleResult.ok(finalAmt, plan.getCurrencyCode());
    }
}
