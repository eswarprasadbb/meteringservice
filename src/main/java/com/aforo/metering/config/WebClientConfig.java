package com.aforo.metering.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Central place to create named WebClient beans.
 * – `ratePlanWebClient` is pre-configured with the Product-RatePlan base URL.
 */
@Configuration
public class WebClientConfig {

    @Bean("productRatePlanWebClient")
    public WebClient productRatePlanWebClient(
            @Value("${rate-plan.base-url}") String baseUrl) {

        return WebClient.builder()
                        .baseUrl(baseUrl)      // e.g. http://13.230.194.245:8080
                        .build();
    }

    @Bean("billableMetricWebClient")
    public WebClient billableMetricWebClient(
            @Value("${billable-metrics.base-url}") String baseUrl) {
        return WebClient.builder()
                .baseUrl(baseUrl) // e.g. http://localhost:8085
                .build();
    }
}
