package com.aforo.metering.repository;

import com.aforo.metering.entity.UsageAggregationSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface UsageAggregationSnapshotRepository extends JpaRepository<UsageAggregationSnapshot, Long> {
    Optional<UsageAggregationSnapshot> findBySubscriptionIdAndMetricIdAndAggregationWindowStartAndAggregationWindowEnd(Long subscriptionId, Long metricId, LocalDateTime aggregationWindowStart, LocalDateTime aggregationWindowEnd);
    // you can add custom queries later if needed
}
