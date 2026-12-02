package com.example.demo.service;

import com.example.demo.entity.RepairOrder;
import com.example.demo.entity.RepairStatus;
import com.example.demo.repository.RepairOrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class StaleOrderCancellationServiceTest {
    @Autowired
    private RepairOrderRepository repository;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;

    @Test
    void secondRunDoesNotChangeOrderAgain() {
        RepairOrder order = new RepairOrder();
        order.setCustomerName("Ivan Petrenko");
        order.setPhone("+380501234567");
        order.setCarBrand("Toyota");
        order.setCarModel("Corolla");
        order.setLicensePlate("CE0001KS");
        order.setIssueDescription("Engine check");
        order.setStatus(RepairStatus.NEW);
        RepairOrder savedOrder = repository.saveAndFlush(order);
        jdbc.update("UPDATE repair_orders SET created_at = ? WHERE id = ?",
                LocalDateTime.now().minusDays(20), savedOrder.getId());
        entityManager.clear();

        StaleOrderCancellationService service =
                new StaleOrderCancellationService(repository);

        service.cancelOldNewOrders(14);
        service.cancelOldNewOrders(14);

        RepairOrder result = repository.findById(savedOrder.getId()).orElseThrow();

        assertThat(result.getStatus()).isEqualTo(RepairStatus.CANCELLED);
    }
}
