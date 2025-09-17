package com.aforo.metering.remote;

import com.aforo.metering.remote.dto.BillableMetricDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Wrapper around the Billable-Metrics REST API.
 * <p>
 * Only one public method is exposed for now: fetch all metrics that may apply to
 * a given product / timestamp.
 * <p>
 * The underlying endpoint (as exposed by the swagger at localhost:8085) is
 * assumed to be:
 *     GET /api/metrics/applicable?productId=&timestamp=…
 * Adjust the URI if your real path differs.
 */
@Slf4j
@Component("billableMetricService")
public class BillableMetricWebClient {

    /** Named bean defined in WebClientConfig. */
    private final WebClient billableMetricWebClient;

    public BillableMetricWebClient(
            @Qualifier("billableMetricWebClient") WebClient billableMetricWebClient) {
        this.billableMetricWebClient = billableMetricWebClient;
    }

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    /**
     * Fetch metrics relevant to the product at the given instant.
     */
    public Mono<List<BillableMetricDTO>> getApplicableMetrics(Long productId, LocalDateTime at) {
        String ts = at.format(ISO);
        log.debug("→ GET /api/metrics/applicable?productId={}&timestamp={}", productId, ts);
        return billableMetricWebClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/metrics/applicable")
                        .queryParam("productId", productId)
                        .queryParam("timestamp", ts)
                        .build())
                .retrieve()
                .bodyToFlux(BillableMetricDTO.class)
                .collectList()
                .doOnNext(list -> log.debug("✅ {} applicable metrics fetched", list.size()))
                .onErrorResume(ex -> {
                    log.warn("❌ Billable-Metrics service unreachable – {}", ex.getMessage());
                    return Mono.just(List.of());
                });
    }

    /** Convenience blocking call for synchronous callers. */
    public List<BillableMetricDTO> getApplicableMetricsSync(Long productId, LocalDateTime at) {
        return getApplicableMetrics(productId, at).block();
    }
}
