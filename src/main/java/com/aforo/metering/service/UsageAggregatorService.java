package com.aforo.metering.service;

import com.aforo.metering.entity.MeteredEvent;
import com.aforo.metering.entity.UsageAggregationSnapshot;
import com.aforo.metering.remote.BillableMetricWebClient;
import com.aforo.metering.remote.dto.BillableMetricDTO;
import com.aforo.metering.repository.UsageAggregationSnapshotRepository;
import com.aforo.metering.util.ConditionEvaluator;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;


/**
 * Core service that turns a raw MeteredEvent into aggregated usage rows.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UsageAggregatorService {

    private final BillableMetricWebClient metricClient;
    private final UsageAggregationSnapshotRepository snapshotRepository;

    /**
     * Process a single event: evaluate conditions and update counters.
     */
    @Transactional
    public void processEvent(MeteredEvent event) {
        log.debug("⚙️  Aggregating event {}", event.getEventId());

        List<BillableMetricDTO> metrics = metricClient
                .getApplicableMetricsSync(event.getProductId(), event.getEventTime());

        if (metrics.isEmpty()) {
            log.debug("No metrics applicable for product {}", event.getProductId());
            return;
        }

        metrics.stream()
                .filter(m -> ConditionEvaluator.matches(event.getPayload(), m.getUsageConditions()))
                .forEach(m -> upsertSnapshot(event, m));
    }

    private void upsertSnapshot(MeteredEvent ev, BillableMetricDTO metric) {
        LocalDateTime[] bounds = computeWindow(metric.getAggregationWindow(), ev.getEventTime());
        LocalDateTime windowStart = bounds[0];
        LocalDateTime windowEnd   = bounds[1];

        UsageAggregationSnapshot snap = snapshotRepository
                .findBySubscriptionIdAndMetricIdAndAggregationWindowStartAndAggregationWindowEnd(
                        ev.getSubscriptionId(), metric.getMetricId(), windowStart, windowEnd)
                .orElse(UsageAggregationSnapshot.builder()
                        .subscriptionId(ev.getSubscriptionId())
                        .metricId(metric.getMetricId())
                        .unit(metric.getUnitOfMeasure())
                        .aggregationWindowStart(windowStart)
                        .aggregationWindowEnd(windowEnd)
                        .aggregatedUsage(BigDecimal.ZERO)
                        .build());

        BigDecimal increment = BigDecimal.ONE; // TODO support SUM from payload
        snap.setAggregatedUsage(snap.getAggregatedUsage().add(increment));
        snap.setSnapshotTime(LocalDateTime.now());
        snapshotRepository.save(snap);
        log.debug("Snapshot upserted: sub={} metric={} usage={}", ev.getSubscriptionId(), metric.getMetricId(), snap.getAggregatedUsage());
    }

    /**
     * Return array[0]=start, array[1]=end based on aggregationWindow value.
     */
    private LocalDateTime[] computeWindow(String window, LocalDateTime ts) {
        if (window == null) window = "DAY";
        switch (window.toUpperCase()) {
            case "HOUR" -> {
                LocalDateTime start = ts.truncatedTo(ChronoUnit.HOURS);
                return new LocalDateTime[]{start, start.plusHours(1).minusNanos(1)};
            }
            case "DAY" -> {
                LocalDateTime start = ts.toLocalDate().atStartOfDay();
                return new LocalDateTime[]{start, start.plusDays(1).minusNanos(1)};
            }
            case "CALENDAR_MONTH", "MONTH" -> {
                LocalDateTime start = ts.withDayOfMonth(1).toLocalDate().atStartOfDay();
                return new LocalDateTime[]{start, start.plusMonths(1).minusNanos(1)};
            }
            default -> {
                // fallback to DAY
                LocalDateTime start = ts.toLocalDate().atStartOfDay();
                return new LocalDateTime[]{start, start.plusDays(1).minusNanos(1)};
            }
        }
    }
}
