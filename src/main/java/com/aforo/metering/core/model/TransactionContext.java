package com.aforo.metering.core.model;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Bag of data passed to a PricingRule.
 * Extra objects (RatePlanDto, etc.) are stored in the attributes map.
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor
public class TransactionContext {

    /* core fields every rule will likely need */
    private final String        customerId;
    private final String        productId;
    private final Long          ratePlanId;
    private final String        ruleType;       // FLAT_RATE, TIERED, …
    private final BigDecimal    units;
    private final String        unitType;       // api_calls, bytes, …
    private final LocalDateTime transactionTime;

    /* catch-all for anything else (RatePlanDto, flags, …) */
    @Builder.Default
    private final Map<String, Object> attributes = new HashMap<>();

    /* convenient helpers -------------------------------------------------- */

    @SuppressWarnings("unchecked")
    public <T> T attr(String key) {
        return (T) attributes.get(key);
    }

    public TransactionContext attribute(String key, Object value) {
        attributes.put(key, value);
        return this;
    }
}
