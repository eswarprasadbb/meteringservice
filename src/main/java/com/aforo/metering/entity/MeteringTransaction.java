package com.aforo.metering.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "metering_transaction")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MeteringTransaction {

    @Id
    @Column(name = "transaction_id", nullable = false, unique = true)
    private String transactionId;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "metric_id")
    private Long metricId;

    @Column(name = "rate_plan_id", nullable = false)
    private Long ratePlanId;

    @Column(name = "unit_type", nullable = false)
    private String unitType;

    @Column(name = "units_consumed", nullable = false)
    private BigDecimal unitsConsumed;

    @Column(name = "calculated_amount", nullable = false)
    private BigDecimal calculatedAmount;

    @Column(name = "currency_code")
    private String currencyCode;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
