# Consolidated Pricing Rule Source

This document gathers the full source of every pricing rule class under `com.aforo.metering.core.rules` for convenient review. Each section lists the original file name followed by its Java source.

---

## FlatFeePricingRule.java
```java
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
```

---

## FreemiumPricingRule.java
```java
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
```

---

## MinimumCommitmentPricingRule.java
```java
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
```

---

## OverageFeePricingRule.java
```java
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
```

---

## SetupFeePricingRule.java
```java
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
```

---

## StairStepPricingRule.java
```java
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
```

---

## TieredPricingRule.java
```java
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
```

---

## UsageBasedPricingRule.java
```java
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
```

---

## VolumePricingRule.java
```java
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
 *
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
```

---

*Generated on 2025-08-04.*
