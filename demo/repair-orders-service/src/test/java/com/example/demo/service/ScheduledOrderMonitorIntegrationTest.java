package com.example.demo.service;

import com.example.demo.config.ScheduledOrderMonitorConfiguration;
import com.example.demo.entity.RepairStatus;
import com.example.demo.repository.RepairOrderRepository;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ScheduledOrderMonitorIntegrationTest {
    @Test void twoSchedulersSharingDatabaseDoNotRunAtSameTime() throws Exception {
        String url = "jdbc:h2:mem:locks-" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        JdbcDataSource db1 = dataSource(url);
        JdbcDataSource db2 = dataSource(url);
        new JdbcTemplate(db1).execute("CREATE TABLE shedlock (name VARCHAR(64) PRIMARY KEY, lock_until TIMESTAMP(3) NOT NULL, locked_at TIMESTAMP(3) NOT NULL, locked_by VARCHAR(255) NOT NULL)");
        RepairOrderRepository first = mock(RepairOrderRepository.class);
        RepairOrderRepository second = mock(RepairOrderRepository.class);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(first.countByStatus(RepairStatus.NEW)).thenAnswer(invocation -> {
            started.countDown();
            if (!release.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("test timed out");
            return 1L;
        });
        try (var context1 = instance(db1, first)) {
            assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
            try (var context2 = instance(db2, second)) {
                Thread.sleep(350);
                verify(first, times(1)).countByStatus(RepairStatus.NEW);
                verify(second, never()).countByStatus(RepairStatus.NEW);
            } finally { release.countDown(); }
        } finally { release.countDown(); }
    }

    private AnnotationConfigApplicationContext instance(DataSource source, RepairOrderRepository repository) {
        var context = new AnnotationConfigApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of(
                "scheduling.order-monitor.fixed-delay", "PT0.05S",
                "scheduling.order-monitor.lock-at-most-for", "PT5S",
                "scheduling.order-monitor.lock-at-least-for", "PT0S")));
        context.registerBean(DataSource.class, () -> source);
        context.registerBean(RepairOrderRepository.class, () -> repository);
        context.register(ScheduledOrderMonitorConfiguration.class, ScheduledOrderMonitor.class);
        context.refresh();
        return context;
    }

    private JdbcDataSource dataSource(String url) {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL(url);
        return source;
    }
}
