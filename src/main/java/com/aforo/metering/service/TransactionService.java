package com.aforo.metering.service;

import com.aforo.metering.core.model.RuleResult;
import com.aforo.metering.dto.PriceCalculationRequest;
import com.aforo.metering.entity.MeteringTransaction;
import com.aforo.metering.repository.MeteringTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Coordinates price calculation with persistence of the resulting MeteringTransaction.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {

    private final PricingEngineService pricingEngineService;
    private final MeteringTransactionRepository repository;

    /**
     * Calculates price for the given request and persists the resulting transaction row.
     * Always persists – even errors – so that billing can be audited later.
     */
    public MeteringTransaction priceAndPersist(PriceCalculationRequest req) {
        log.debug("🧮 Calculating and persisting transaction for subscription {}", req.getSubscriptionId());
        RuleResult rr = pricingEngineService.calculatePrice(req);

        MeteringTransaction tx = toEntity(req, rr);
        MeteringTransaction saved = repository.save(tx);
        log.debug("💾 MeteringTransaction saved id={} status={}", saved.getTransactionId(), saved.getStatus());
        return saved;
    }

    /**
     * Maps the request + rule result into a persistence entity.
     */
    private MeteringTransaction toEntity(PriceCalculationRequest req, RuleResult rr) {
        return MeteringTransaction.builder()
                .transactionId(UUID.randomUUID().toString())
                .subscriptionId(req.getSubscriptionId())
                .ratePlanId(req.getRatePlanId())
                .metricId(req.getMetricId())
                .unitType(req.getUnitType())
                .unitsConsumed(req.getUnits())
                .calculatedAmount(rr.getCalculatedAmount())
                .currencyCode(rr.getCurrencyCode())
                .status(rr.getStatus())
                .errorMessage(rr.getErrorMessage())
                .createdAt(LocalDateTime.now())
                .build();
    }
}
