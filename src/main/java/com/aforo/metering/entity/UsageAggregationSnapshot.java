package com.aforo.metering.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "usage_aggregation_snapshot")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class UsageAggregationSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long snapshotId;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "metric_id", nullable = false)
    private Long metricId;

    @Column(name = "aggregated_usage", nullable = false)
    private BigDecimal aggregatedUsage;

    @Column(name = "unit", nullable = false)
    private String unit;

    @Column(name = "window_start", nullable = false)
    private LocalDateTime aggregationWindowStart;

    @Column(name = "window_end", nullable = false)
    private LocalDateTime aggregationWindowEnd;

    @Column(name = "snapshot_time", nullable = false)
    private LocalDateTime snapshotTime;

    @Column(name = "group_by_key")
    private String groupByKey;
}
