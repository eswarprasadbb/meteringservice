package com.aforo.metering.controller;

import com.aforo.metering.entity.MeteringTransaction;
import com.aforo.metering.repository.MeteringTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final MeteringTransactionRepository repository;

    @GetMapping("/{id}")
    public MeteringTransaction findOne(@PathVariable String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
    }

    // In future we could add filtering endpoints (by subscriptionId, date range, etc.)
}
