package com.aforo.metering.remote;

import com.aforo.metering.remote.dto.RatePlanDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * WebClient wrapper that retrieves a RatePlan and selectively enriches it with child pricing
 * blocks based on the plan's pricingModel.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RatePlanWebClient {

    /** WebClient configured with the Product-RatePlan base URL (injected via config). */
    private final WebClient productRatePlanWebClient;

    /* ---------- Public API ---------- */

    /**
     * Reactive fetch returning an enriched RatePlan.
     */
    public Mono<RatePlanDTO> getRatePlan(Long ratePlanId) {
        log.debug("→ GET /api/rateplans/{}", ratePlanId);
        return productRatePlanWebClient.get()
                .uri("/api/rateplans/{id}", ratePlanId)
                .retrieve()
                .bodyToMono(RatePlanDTO.class)
                .flatMap(rp -> enrich(rp, ratePlanId))
                .doOnNext(rp -> log.debug("✅ Enriched RatePlan: {}", rp))
                .onErrorResume(ex -> {
                    log.warn("❌ ratePlan {} unreachable – {}", ratePlanId, ex.getMessage());
                    return Mono.empty();
                });
    }

    /** Blocking convenience for legacy callers. */
    public RatePlanDTO getRatePlanById(Long id) {
        return getRatePlan(id).block();
    }

    /* ---------- Enrichment ---------- */

    private Mono<RatePlanDTO> enrich(RatePlanDTO rp, Long id) {
        String model = rp.getPricingModel() == null ? "" : rp.getPricingModel().toUpperCase();
        Mono<RatePlanDTO> mono = Mono.just(rp);

        switch (model) {
            case "FLAT_FEE" -> mono = mono.flatMap(curr -> fetchFlatFee(curr, id));
            case "VOLUME_PRICING", "VOLUME" -> mono = mono.flatMap(curr -> fetchVolumePricing(curr, id));
            case "TIERED_PRICING", "TIERED" -> mono = mono.flatMap(curr -> fetchTieredPricing(curr, id));
            case "USAGE_BASED", "USAGE" -> mono = mono.flatMap(curr -> fetchUsageBased(curr, id));
            case "STAIR_STEP_PRICING", "STAIR_STEP", "STAIRSTEP" -> mono = mono.flatMap(curr -> fetchStairStepPricing(curr, id));
            default -> mono = mono
                    .flatMap(curr -> fetchFlatFee(curr, id))
                    .flatMap(curr -> fetchVolumePricing(curr, id))
                    .flatMap(curr -> fetchTieredPricing(curr, id))
                    .flatMap(curr -> fetchStairStepPricing(curr, id))
                    .flatMap(curr -> fetchUsageBased(curr, id)); // broad fallback
        }

        // Optional add-ons (safe for any model)
        return mono.flatMap(curr -> fetchSetupFeeIfNeeded(curr, id))
                   .flatMap(curr -> fetchOverageIfNeeded(curr, id))
                   .flatMap(curr -> fetchMinimumCommitmentIfNeeded(curr, id))
                   .flatMap(curr -> fetchFreemiumIfNeeded(curr, id));
    }

    /* ---------- Child fetch helpers ---------- */

    private Mono<RatePlanDTO> fetchFlatFee(RatePlanDTO rp, Long id) {
        if (rp.getFlatFee() != null) return Mono.just(rp);
        return productRatePlanWebClient.get()
                .uri("/api/rateplans/{id}/flatfee", id)
                .retrieve()
                .bodyToMono(com.aforo.metering.remote.dto.FlatFeeDetailsDTO.class)
                .map(dto -> {
                    RatePlanDTO.FlatFeeDTO block = new RatePlanDTO.FlatFeeDTO();
                    block.setAmount(dto.getFlatFeeAmount());
                    block.setUsageLimit(dto.getUsageLimit());
                    rp.setFlatFee(block);
                    log.debug("FlatFee fetched: amount={} limit={}", dto.getFlatFeeAmount(), dto.getUsageLimit());
                    return rp;
                })
                .onErrorResume(ex -> {
                    log.warn("flatfee endpoint failed {} – {}", id, ex.getMessage());
                    return Mono.just(rp);
                });
    }

    private Mono<RatePlanDTO> fetchVolumePricing(RatePlanDTO rp, Long id) {
        List<RatePlanDTO.VolumeDTO> existing = rp.getVolumePricing();
        if (existing != null && !existing.isEmpty()) return Mono.just(rp);

        // First try the canonical endpoint that should return an array
        return fetchVolumeList("/api/rateplans/{id}/volume-pricing", id)
                .flatMap(list -> {
                    if (!list.isEmpty()) {
                        rp.setVolumePricing(list);
                        log.debug("VolumePricing fetched from canonical endpoint: {} items", list.size());
                        return Mono.just(rp);
                    }
                    // Fallback #1 – some older versions expose without the dash
                    return fetchVolumeList("/api/rateplans/{id}/volumepricing", id)
                            .flatMap(list2 -> {
                                if (!list2.isEmpty()) {
                                    rp.setVolumePricing(list2);
                                    log.debug("VolumePricing fetched from legacy endpoint: {} items", list2.size());
                                }
                                return Mono.just(rp);
                            });
                })
                .onErrorResume(ex -> {
                    log.warn("All volumePricing endpoint variations failed for {} – {}", id, ex.getMessage());
                    return Mono.just(rp);
                });
    }

    /** Helper that attempts to read a list of VolumeDTOs from the given URI template. */
    private Mono<List<RatePlanDTO.VolumeDTO>> fetchVolumeList(String uriTemplate, Long id) {
        return productRatePlanWebClient.get()
                .uri(uriTemplate, id)
                .retrieve()
                .bodyToFlux(RatePlanDTO.VolumeDTO.class)
                .collectList()
                .onErrorResume(ex -> {
                    // If the endpoint returns a single object, attempt to read it and wrap into a list.
                    return productRatePlanWebClient.get()
                            .uri(uriTemplate, id)
                            .retrieve()
                            .bodyToMono(RatePlanDTO.VolumeDTO.class)
                            .map(List::of)
                            .onErrorResume(inner -> {
                                log.debug("VolumePricing fetch failed at {} – {}", uriTemplate, inner.getMessage());
                                return Mono.just(List.of());
                            });
                });
    }

    private Mono<RatePlanDTO> fetchTieredPricing(RatePlanDTO rp, Long id) {
        List<RatePlanDTO.TieredDTO> existing = rp.getTieredPricing();
        if (existing != null && !existing.isEmpty()) return Mono.just(rp);

        return fetchTieredList("/api/rateplans/{id}/tiered-pricing", id)
                .flatMap(list -> {
                    if (!list.isEmpty()) {
                        rp.setTieredPricing(list);
                        log.debug("TieredPricing fetched from canonical endpoint: {} items", list.size());
                        return Mono.just(rp);
                    }
                    // fallback without dash
                    return fetchTieredList("/api/rateplans/{id}/tieredpricing", id)
                            .map(list2 -> {
                                if (!list2.isEmpty()) {
                                    rp.setTieredPricing(list2);
                                    log.debug("TieredPricing fetched from legacy endpoint: {} items", list2.size());
                                }
                                return rp;
                            });
                })
                .onErrorResume(ex -> {
                    log.warn("All tieredPricing endpoint variations failed for {} – {}", id, ex.getMessage());
                    return Mono.just(rp);
                });
    }

    private Mono<List<RatePlanDTO.TieredDTO>> fetchTieredList(String uriTemplate, Long id) {
        return productRatePlanWebClient.get()
                .uri(uriTemplate, id)
                .retrieve()
                .bodyToFlux(RatePlanDTO.TieredDTO.class)
                .collectList()
                .onErrorResume(ex -> {
                    return productRatePlanWebClient.get()
                            .uri(uriTemplate, id)
                            .retrieve()
                            .bodyToMono(RatePlanDTO.TieredDTO.class)
                            .map(List::of)
                            .onErrorResume(inner -> {
                                log.debug("TieredPricing fetch failed at {} – {}", uriTemplate, inner.getMessage());
                                return Mono.just(List.of());
                            });
                });
    }


    private Mono<RatePlanDTO> fetchUsageBased(RatePlanDTO rp, Long id) {
        if (rp.getUsageBased() != null) return Mono.just(rp);
        return productRatePlanWebClient.get()
                .uri("/api/rateplans/{id}/usage-based", id)
                .retrieve()
                .bodyToMono(RatePlanDTO.UsageBasedDTO.class)
                .map(dto -> {
                    rp.setUsageBased(dto);
                    log.debug("UsageBased fetched: perUnitAmount={}", dto.getPerUnitAmount());
                    return rp;
                })
                .onErrorResume(ex -> {
                    // try legacy path without dash
                    return productRatePlanWebClient.get()
                            .uri("/api/rateplans/{id}/usagebased", id)
                            .retrieve()
                            .bodyToMono(RatePlanDTO.UsageBasedDTO.class)
                            .map(dto -> {
                                rp.setUsageBased(dto);
                                log.debug("UsageBased fetched from legacy path: perUnitAmount={}", dto.getPerUnitAmount());
                                return rp;
                            })
                            .onErrorResume(inner -> {
                                log.warn("usageBased endpoint failed {} – {}", id, inner.getMessage());
                                return Mono.just(rp);
                            });
                });
    }

    private Mono<RatePlanDTO> fetchStairStepPricing(RatePlanDTO rp, Long id) {
        List<RatePlanDTO.StairStepDTO> existing = rp.getStairStepPricing();
        if (existing != null && !existing.isEmpty()) return Mono.just(rp);

        return fetchStairStepList("/api/rateplans/{id}/stair-step-pricing", id)
                .flatMap(list -> {
                    if (!list.isEmpty()) {
                        rp.setStairStepPricing(list);
                        log.debug("StairStepPricing fetched from canonical endpoint: {} items", list.size());
                        return Mono.just(rp);
                    }
                    return fetchStairStepList("/api/rateplans/{id}/stairstep-pricing", id)
                            .map(list2 -> {
                                if (!list2.isEmpty()) {
                                    rp.setStairStepPricing(list2);
                                    log.debug("StairStepPricing fetched from legacy endpoint: {} items", list2.size());
                                }
                                return rp;
                            });
                })
                .onErrorResume(ex -> {
                    log.warn("All stairStepPricing endpoint variations failed for {} – {}", id, ex.getMessage());
                    return Mono.just(rp);
                });
    }

    private Mono<List<RatePlanDTO.StairStepDTO>> fetchStairStepList(String uriTemplate, Long id) {
        return productRatePlanWebClient.get()
                .uri(uriTemplate, id)
                .retrieve()
                .bodyToFlux(RatePlanDTO.StairStepDTO.class)
                .collectList()
                .onErrorResume(ex -> {
                    return productRatePlanWebClient.get()
                            .uri(uriTemplate, id)
                            .retrieve()
                            .bodyToMono(RatePlanDTO.StairStepDTO.class)
                            .map(List::of)
                            .onErrorResume(inner -> {
                                log.debug("StairStepPricing fetch failed at {} – {}", uriTemplate, inner.getMessage());
                                return Mono.just(List.of());
                            });
                });
    }

    private Mono<RatePlanDTO> fetchSetupFeeIfNeeded(RatePlanDTO rp, Long id) {
        if (rp.getSetupFee() != null) return Mono.just(rp);
        return productRatePlanWebClient.get()
                .uri("/api/rateplans/{id}/setupfees", id)
                .retrieve()
                .bodyToFlux(RatePlanDTO.SetupFeeDTO.class)
                .next()
                .map(dto -> {
                    rp.setSetupFee(dto);
                    log.debug("SetupFee fetched: {}", dto.getSetupFee());
                    return rp;
                })
                .switchIfEmpty(Mono.just(rp))
                .onErrorResume(ex -> {
                    log.warn("setupfees endpoint failed {} – {}", id, ex.getMessage());
                    return Mono.just(rp);
                });
    }

    private Mono<RatePlanDTO> fetchOverageIfNeeded(RatePlanDTO rp, Long id) {
        if (!overageMissing(rp)) return Mono.just(rp);
        return productRatePlanWebClient.get()
                .uri("/api/rateplans/{id}/overagecharges", id)
                .retrieve()
                .bodyToFlux(RatePlanDTO.OverageChargeDTO.class)
                .collectList()
                .map(list -> {
                    rp.setOverageCharges(list);
                    log.debug("OverageCharges fetched: {} items", list.size());
                    return rp;
                })
                .onErrorResume(ex -> {
                    log.warn("overagecharges endpoint failed {} – {}", id, ex.getMessage());
                    return Mono.just(rp);
                });
    }

    private Mono<RatePlanDTO> fetchMinimumCommitmentIfNeeded(RatePlanDTO rp, Long id) {
        if (rp.getMinimumCommitment() != null) return Mono.just(rp);
        return productRatePlanWebClient.get()
                .uri("/api/rateplans/{id}/minimumcommitments", id)
                .retrieve()
                .bodyToFlux(RatePlanDTO.MinimumCommitmentDTO.class)
                .next()
                .map(dto -> {
                    rp.setMinimumCommitment(dto);
                    log.debug("MinimumCommitment fetched: usage={} charge={}", dto.getMinimumUsage(), dto.getMinimumCharge());
                    return rp;
                })
                .switchIfEmpty(Mono.just(rp))
                .onErrorResume(ex -> {
                    log.warn("minimumcommitments endpoint failed {} – {}", id, ex.getMessage());
                    return Mono.just(rp);
                });
    }

    private Mono<RatePlanDTO> fetchFreemiumIfNeeded(RatePlanDTO rp, Long id) {
        if (rp.getFreemium() != null) return Mono.just(rp);
        return productRatePlanWebClient.get()
                .uri("/api/rateplans/{id}/freemiums", id)
                .retrieve()
                .bodyToFlux(RatePlanDTO.FreemiumDTO.class)
                .next()
                .map(dto -> {
                    rp.setFreemium(dto);
                    log.debug("Freemium fetched: type={} units={} trial={}d",
                              dto.getFreemiumType(), dto.getFreeUnits(), dto.getFreeTrialDuration());
                    return rp;
                })
                .switchIfEmpty(Mono.just(rp))
                .onErrorResume(ex -> {
                    log.warn("freemiums endpoint failed {} – {}", id, ex.getMessage());
                    return Mono.just(rp);
                });
    }

    private boolean overageMissing(RatePlanDTO rp) {
        return rp.getOverageCharges() == null || rp.getOverageCharges().isEmpty();
    }
}