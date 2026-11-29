package com.stageflow.bookingservice.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Outbound headers for booking-service -> event-service calls.
 *
 * 1. Authorization: forwards the caller's JWT when the call happens inside a user request.
 * 2. X-Internal-Key: the shared service secret, sent on every call. event-service requires
 *    it for reserve/release-capacity, which also run from the hold-expiry job where there
 *    is no user and no JWT.
 *
 * Feign resolves "event-service" through Eureka and Spring Cloud LoadBalancer, so these
 * calls are spread round-robin across every running event-service instance.
 */
@Configuration
public class FeignClientConfig {

    @Bean
    public RequestInterceptor outboundHeaders(@Value("${stageflow.internal.key}") String internalKey) {
        return (RequestTemplate template) -> {
            template.header("X-Internal-Key", internalKey);

            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();

            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                String authHeader = request.getHeader("Authorization");
                if (authHeader != null && !authHeader.isBlank()) {
                    template.header("Authorization", authHeader);
                }
            }
        };
    }
}
