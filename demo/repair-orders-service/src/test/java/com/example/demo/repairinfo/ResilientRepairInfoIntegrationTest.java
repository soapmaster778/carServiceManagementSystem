package com.example.demo.repairinfo;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "resilience4j.retry.instances.repairCatalog.max-attempts=2",
        "resilience4j.retry.instances.repairCatalog.wait-duration=10ms",
        "resilience4j.circuitbreaker.instances.repairCatalog.sliding-window-size=2",
        "resilience4j.circuitbreaker.instances.repairCatalog.minimum-number-of-calls=2",
        "resilience4j.circuitbreaker.instances.repairCatalog.wait-duration-in-open-state=200ms"
})
class ResilientRepairInfoIntegrationTest {
    @Autowired RepairInfoLookup lookup;
    @Autowired CircuitBreakerRegistry registry;
    @MockitoBean(name = "rawRepairInfoAdapter") RepairInfoLookup client;

    @BeforeEach void resetState() { registry.circuitBreaker("repairCatalog").reset(); reset(client); }

    @Test void retriesTemporaryFailureButNotMissingItem() {
        when(client.getPartsPrice("brakes")).thenThrow(new RepairInfoUnavailableException(new RuntimeException("offline")))
                .thenReturn(BigDecimal.TEN);
        assertThat(lookup.getPartsPrice("brakes")).isEqualByComparingTo("10");
        verify(client, times(2)).getPartsPrice("brakes");
        registry.circuitBreaker("repairCatalog").reset();
        when(client.getLaborPrice("missing")).thenThrow(new RepairInfoNotFoundException("missing"));
        assertThatThrownBy(() -> lookup.getLaborPrice("missing")).isInstanceOf(RepairInfoNotFoundException.class);
        verify(client, times(1)).getLaborPrice("missing");
        assertThat(registry.circuitBreaker("repairCatalog").getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test void opensRejectsThenRecoversAfterSuccessfulProbes() throws Exception {
        CircuitBreaker breaker = registry.circuitBreaker("repairCatalog");
        when(client.getDurationMinutes("brakes")).thenThrow(new RepairInfoUnavailableException(new RuntimeException("offline")));
        assertThatThrownBy(() -> lookup.getDurationMinutes("brakes")).isInstanceOf(RepairInfoUnavailableException.class);
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        int calls = mockingDetails(client).getInvocations().size();
        assertThatThrownBy(() -> lookup.getDurationMinutes("brakes")).isInstanceOf(RepairCatalogCircuitOpenException.class);
        assertThat(mockingDetails(client).getInvocations()).hasSize(calls);

        Thread.sleep(300);
        doReturn(90).when(client).getDurationMinutes("brakes");
        assertThat(lookup.getDurationMinutes("brakes")).isEqualTo(90);
        assertThat(lookup.getDurationMinutes("brakes")).isEqualTo(90);
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }
}
