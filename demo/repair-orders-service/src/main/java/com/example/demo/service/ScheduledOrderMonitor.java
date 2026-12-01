package com.example.demo.service;

import com.example.demo.entity.RepairStatus;
import com.example.demo.repository.RepairOrderRepository;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "scheduling.order-monitor.enabled", havingValue = "true", matchIfMissing = true)
public class ScheduledOrderMonitor {
    private static final Logger log = LoggerFactory.getLogger(ScheduledOrderMonitor.class);
    private final RepairOrderRepository repository;

    public ScheduledOrderMonitor(RepairOrderRepository repository) { this.repository = repository; }

    @Scheduled(fixedDelayString = "${scheduling.order-monitor.fixed-delay:PT1M}")
    @SchedulerLock(name = "monitor-new-repair-orders",
            lockAtMostFor = "${scheduling.order-monitor.lock-at-most-for:PT5M}",
            lockAtLeastFor = "${scheduling.order-monitor.lock-at-least-for:PT5S}")
    public void logNewOrders() {
        log.info("Scheduled order monitor: {} new repair orders", repository.countByStatus(RepairStatus.NEW));
    }
}
