package com.aforo.metering.remote.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Flattened view of a Rate-Plan as delivered by product-rateplan-service.
 * Metering is strictly READ-ONLY; it never mutates these structures.
 */
@Data
public class RatePlanDTO {

    // ---------- Core ----------
    private Long   ratePlanId;
    private Long   productId;      // if the upstream payload includes it
    private String name;           // e.g. "Basic 2025"
    private String pricingModel;   // FLAT_FEE, USAGE_BASED, TIERED, VOLUME, STAIR_STEP …
    private String currencyCode;   // USD, EUR …

    // ---------- Individual pricing blocks (nullable) ----------
    private FlatFeeDTO               flatFee;             // 1-to-1
    private UsageBasedDTO            usageBased;          // 1-to-1
    private List<TieredDTO>          tieredPricing;       // zero-or-more
    private List<VolumeDTO>          volumePricing;       // zero-or-more
    private List<StairStepDTO>       stairStepPricing;    // zero-or-more
    private List<OverageChargeDTO>   overageCharges;      // zero-or-more
    private MinimumCommitmentDTO     minimumCommitment;   // 1-to-0/1
    private FreemiumDTO              freemium;            // 1-to-0/1
    private SetupFeeDTO              setupFee;            // 1-to-0/1

    // ---------- Sub-DTOs ----------
    @Data
    public static class FlatFeeDTO {
        private BigDecimal amount;         // 199.00
        private Integer    usageLimit;     // calls / GB / users allowed
    }

    @Data
    public static class UsageBasedDTO {
        private BigDecimal perUnitAmount;  // 0.001
    }

    @Data
    public static class TieredDTO {
        private Integer     startRange;    // inclusive
        private Integer     endRange;      // nullable = infinity
        private BigDecimal  unitPrice;
        private String      tierBracket;   // e.g. "TIER_1"
    }

    @Data
    public static class VolumeDTO {
        private Integer     startRange;
        private Integer     endRange;
        private BigDecimal  unitPrice;
        private String      volumeBracket; // e.g. "BLOCK_A"
    }

    @Data
    public static class StairStepDTO {
        private Integer     usageThresholdStart;
        private Integer     usageThresholdEnd; // nullable = infinity
        private BigDecimal  monthlyCharge;
        private String      stairBracket;      // "SMALL" / "MEDIUM" …
    }

    @Data
    public static class OverageChargeDTO {
        private BigDecimal overageUnitRate;
        private Integer    graceBuffer;        // optional freebies
    }

    @Data
    public static class MinimumCommitmentDTO {
        private Integer minimumUsage;
        private Integer minimumCharge;
    }

    @Data
    public static class FreemiumDTO {
        private String     freemiumType;       // FREE_UNITS / TRIAL
        private Integer    freeUnits;
        private Integer    freeTrialDuration;  // days
        private LocalDate  startDate;
        private LocalDate  endDate;
    }

    @Data
    public static class SetupFeeDTO {
        private BigDecimal setupFee;
        private Integer    applicationTiming; // e.g. 0 = upfront, 1 = first invoice …
        private String     invoiceDescription;
    }
}
