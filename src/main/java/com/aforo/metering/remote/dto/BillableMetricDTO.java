package com.aforo.metering.remote.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO mirroring the BillableMetric entity that lives in the Billable-Metrics service.
 * Only the properties actually required by the Metering service are exposed here.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillableMetricDTO {

    private Long metricId;

    private String metricName;

    private Long productId;

    private String version;

    private String unitOfMeasure;

    private String description;

    private String aggregationFunction;

    private String aggregationWindow;

    /** Attached usage-level filtering rules. */
    private List<UsageConditionDTO> usageConditions;
}
