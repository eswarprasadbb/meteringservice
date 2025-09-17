package com.aforo.metering.core.model;

import lombok.*;
import java.math.BigDecimal;

/** Outcome returned by every PricingRule. */
@Getter
@Builder
@AllArgsConstructor
public class RuleResult {

    /** OK / ERROR / PARTIAL … keep it simple for now */
    private final String      status;
    private final BigDecimal  calculatedAmount;   // null when error
    private final String      currencyCode;       // USD, EUR …
    private final String      errorMessage;       // populated on failure

    /* handy factory helpers */
    public static RuleResult ok(BigDecimal amt, String ccy) {
        return RuleResult.builder()
                         .status("OK")
                         .calculatedAmount(amt)
                         .currencyCode(ccy)
                         .build();
    }
    public static RuleResult error(String msg) {
        return RuleResult.builder()
                         .status("ERROR")
                         .errorMessage(msg)
                         .build();
    }

    /** Convenience predicates */
    public boolean isError() {
        return "ERROR".equalsIgnoreCase(status);
    }
    public boolean isOk() {
        return "OK".equalsIgnoreCase(status);
    }
}
