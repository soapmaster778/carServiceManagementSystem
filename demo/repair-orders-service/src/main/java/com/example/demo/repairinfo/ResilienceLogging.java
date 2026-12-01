package com.example.demo.repairinfo;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class ResilienceLogging {
    private static final Logger log = LoggerFactory.getLogger(ResilienceLogging.class);

    public ResilienceLogging(RetryRegistry retries, CircuitBreakerRegistry breakers) {
        retries.retry("repairCatalog").getEventPublisher().onRetry(event ->
                log.warn("Repair catalog retry {} after {}: {}", event.getNumberOfRetryAttempts(),
                        event.getWaitInterval(), event.getLastThrowable().getMessage()));
        breakers.circuitBreaker("repairCatalog").getEventPublisher().onStateTransition(event ->
                log.info("Repair catalog circuit state changed: {}", event.getStateTransition()));
    }
}
