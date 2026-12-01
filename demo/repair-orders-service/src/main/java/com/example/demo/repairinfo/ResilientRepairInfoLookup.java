package com.example.demo.repairinfo;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Service
@Primary
public class ResilientRepairInfoLookup implements RepairInfoLookup {
    private final RepairInfoLookup client;
    public ResilientRepairInfoLookup(@Qualifier("rawRepairInfoAdapter") RepairInfoLookup client) { this.client = client; }

    @Retry(name = "repairCatalog")
    @CircuitBreaker(name = "repairCatalog", fallbackMethod = "priceFallback")
    public BigDecimal getPartsPrice(String code) { return client.getPartsPrice(code); }

    @Retry(name = "repairCatalog")
    @CircuitBreaker(name = "repairCatalog", fallbackMethod = "priceFallback")
    public BigDecimal getLaborPrice(String code) { return client.getLaborPrice(code); }

    @Retry(name = "repairCatalog")
    @CircuitBreaker(name = "repairCatalog", fallbackMethod = "durationFallback")
    public int getDurationMinutes(String code) { return client.getDurationMinutes(code); }

    private BigDecimal priceFallback(String code, CallNotPermittedException exception) {
        throw new RepairCatalogCircuitOpenException(exception);
    }

    private int durationFallback(String code, CallNotPermittedException exception) {
        throw new RepairCatalogCircuitOpenException(exception);
    }
}
