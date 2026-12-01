package com.example.demo.service;

import com.example.demo.dto.RepairOrderDto;
import com.example.demo.entity.RepairStatus;
import com.example.demo.exception.IdempotencyConflictException;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IdempotentOrderServiceTest {
    private JdbcTemplate jdbc;
    private RepairOrderService orders;
    private IdempotentOrderService service;
    private RepairOrderDto request;
    private RepairOrderDto response;

    @BeforeEach void setup() {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:idem-" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE idempotent_requests (user_id VARCHAR(200), request_key VARCHAR(200), request_hash VARCHAR(64), response_body CLOB, PRIMARY KEY (user_id, request_key))");
        jdbc.execute("CREATE TABLE created_orders (id BIGINT PRIMARY KEY)");
        orders = mock(RepairOrderService.class);
        service = new IdempotentOrderService(jdbc, new TransactionTemplate(new DataSourceTransactionManager(dataSource)), orders, new ObjectMapper());
        request = new RepairOrderDto(null, "Client", "+380501112233", "Toyota", "Corolla", "AA1234BB", "Diagnostics", RepairStatus.NEW, null);
        response = new RepairOrderDto(1L, "Client", "+380501112233", "Toyota", "Corolla", "AA1234BB", "Diagnostics", RepairStatus.NEW, LocalDateTime.of(2026, 1, 1, 12, 0));
    }

    @Test void sameKeyReplaysResponseAndDifferentUsersAreIndependent() {
        when(orders.create(request)).thenReturn(response);
        assertThat(service.create("alice", "key", request)).isEqualTo(response);
        assertThat(service.create("alice", "key", request)).isEqualTo(response);
        assertThat(service.create("bob", "key", request)).isEqualTo(response);
        verify(orders, times(2)).create(request);
        RepairOrderDto different = new RepairOrderDto(null, "Other", "+380501112233", "Toyota", "Corolla", "AA1234BB", "Diagnostics", RepairStatus.NEW, null);
        assertThatThrownBy(() -> service.create("alice", "key", different)).isInstanceOf(IdempotencyConflictException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM idempotent_requests", Integer.class)).isEqualTo(2);
    }

    @Test void failureRollsBackOrderAndKeySoRetryCanSucceed() {
        when(orders.create(request)).thenAnswer(invocation -> { jdbc.update("INSERT INTO created_orders VALUES (1)"); throw new IllegalStateException("failure"); })
                .thenAnswer(invocation -> { jdbc.update("INSERT INTO created_orders VALUES (1)"); return response; });
        assertThatThrownBy(() -> service.create("alice", "key", request)).isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM created_orders", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM idempotent_requests", Integer.class)).isZero();
        assertThat(service.create("alice", "key", request)).isEqualTo(response);
    }

    @Test void concurrentSameKeyCreatesOnlyOneOrder() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(orders.create(any())).thenAnswer(invocation -> {
            jdbc.update("INSERT INTO created_orders VALUES (1)");
            started.countDown();
            if (!release.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("timed out");
            return response;
        });
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> service.create("alice", "key", request));
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            var second = executor.submit(() -> service.create("alice", "key", request));
            release.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(response);
            assertThat(second.get(10, TimeUnit.SECONDS)).isEqualTo(response);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM created_orders", Integer.class)).isEqualTo(1);
            verify(orders, times(1)).create(request);
        } finally { release.countDown(); executor.shutdownNow(); }
    }
}
