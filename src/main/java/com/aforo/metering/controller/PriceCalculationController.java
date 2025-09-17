package com.aforo.metering.controller;

import com.aforo.metering.dto.PriceCalculationRequest;
import com.aforo.metering.entity.MeteringTransaction;
import com.aforo.metering.service.TransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pricing")
@RequiredArgsConstructor
public class PriceCalculationController {

    private final TransactionService transactionService;

    @PostMapping("/calculate")
    public ResponseEntity<MeteringTransaction> calculate(
            @Validated @RequestBody PriceCalculationRequest req) {
        MeteringTransaction tx = transactionService.priceAndPersist(req);
        return tx.getStatus() != null && tx.getStatus().equalsIgnoreCase("ERROR")
                ? ResponseEntity.badRequest().body(tx)
                : ResponseEntity.ok(tx);
    }
}

