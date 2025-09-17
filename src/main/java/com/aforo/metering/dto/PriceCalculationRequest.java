package com.aforo.metering.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Builder.Default;
import lombok.Data;
import lombok.Singular;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Generic request payload to calculate price for a metered transaction.
 * Concrete rule-specific parameters ride in additionalParameters.
 */
@Data
@Builder
public class PriceCalculationRequest {

    @NotBlank
    private String customerId;

    /** Optional – keeps product context for analytics */
    private String productId;

    /** Optional – subscription we will invoice */
    private Long subscriptionId;

    /** Optional – metric identifier for usage-based plans */
    private Long metricId;

    /** Required – which Rate-Plan we’re pricing against */
    @NotNull
    private Long ratePlanId;

    /** Which PricingRule bean to invoke (FLAT_RATE, USAGE_BASED, TIERED …) */
    @NotBlank
    private String ruleType;

    /** Raw usage we’re charging for */
    @NotNull
    private BigDecimal units;

    /** Unit label – e.g. API_CALLS, GB, USERS */
    @NotBlank
    private String unitType;

    /** Timestamp of the event / aggregation being billed */
    @Default
    private LocalDateTime transactionTime = LocalDateTime.now();

    /** Free-form extras a rule might need */
    @Singular("param")
    private Map<String, Object> additionalParameters;

    /* Convenience setters to keep additionalParameters in sync */

    private Integer apiCallsUsed;
    private Integer storageUsedGb;
    private Integer userAccountsUsed;

    public void setApiCallsUsed(Integer apiCallsUsed) {
        this.apiCallsUsed = apiCallsUsed;
        addParam("apiCallsUsed", apiCallsUsed);
    }

    public void setStorageUsedGb(Integer storageUsedGb) {
        this.storageUsedGb = storageUsedGb;
        addParam("storageUsedGb", storageUsedGb);
    }

    public void setUserAccountsUsed(Integer userAccountsUsed) {
        this.userAccountsUsed = userAccountsUsed;
        addParam("userAccountsUsed", userAccountsUsed);
    }

    /* Helper */
    private void addParam(String k, Object v) {
        if (additionalParameters == null) additionalParameters = new HashMap<>();
        additionalParameters.put(k, v);
    }
}
