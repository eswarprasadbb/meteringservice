package com.aforo.metering.remote.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * Consolidated small DTOs for child pricing endpoints.
 */
public class ChildPricingDTOs {

    @Data
    public static class SetupFeeDTO {
        private BigDecimal setupFee;
        private String currencyCode;
    }

    @Data
    public static class OverageChargeDTO {
        private BigDecimal overageUnitRate;
        private Integer graceBuffer;
    }

    @Data
    public static class MinimumCommitmentDTO {
        private Integer minimumUsage;
        private Integer minimumCharge;
    }

    @Data
    public static class FreemiumDTO {
        private String freemiumType;
        private Integer freeUnits;
        private Integer freeTrialDuration;
    }

    @Data
    public static class DiscountDTO {
        private BigDecimal discountPercent;
    }
}
