package com.aforo.metering.remote.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Lightweight DTO mirroring UsageCondition definition that lives in the
 * Billable-Metrics service.  Only the fields required by Metering for rule
 * evaluation are included.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UsageConditionDTO {

    /** JSON path within the event payload to evaluate. */
    private String dimension;

    /** Operator such as EQUALS, NOT_EQUALS, STARTS_WITH, REGEX, etc. */
    private String operator;

    /** Expected value to compare to. */
    private String value;
}
