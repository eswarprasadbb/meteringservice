package com.aforo.metering.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "metered_event")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MeteredEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true)
    private String eventId;

    @Column(name = "subscription_id", nullable = false)
    private Long subscriptionId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "rate_plan_id", nullable = false)
    private Long ratePlanId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "event_time", nullable = false)
    private LocalDateTime eventTime;

    @Column(name = "payload", columnDefinition = "TEXT")
    private String payload;

    @Column(name = "ingested_at", nullable = false)
    private LocalDateTime ingestedAt;
}