package com.aforo.metering.repository;

import com.aforo.metering.entity.MeteringTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MeteringTransactionRepository extends JpaRepository<MeteringTransaction, String> {
    // you can add methods to filter by subscription, date ranges, etc.
}
