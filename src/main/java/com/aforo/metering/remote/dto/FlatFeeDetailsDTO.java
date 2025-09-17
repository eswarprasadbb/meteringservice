package com.aforo.metering.remote.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * Payload returned by /api/rateplans/{id}/flatfee endpoint.
 */
@Data
public class FlatFeeDetailsDTO {
    private Long       ratePlanId;
    private BigDecimal flatFeeAmount;
    private Integer    usageLimit;
}
