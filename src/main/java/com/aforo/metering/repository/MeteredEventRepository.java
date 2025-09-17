package com.aforo.metering.repository;

import com.aforo.metering.entity.MeteredEvent;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MeteredEventRepository extends JpaRepository<MeteredEvent, Long> {
    // find by eventId if you ever need idempotency checks
    Optional<MeteredEvent> findByEventId(String eventId);
}
