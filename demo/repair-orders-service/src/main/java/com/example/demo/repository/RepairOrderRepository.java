package com.example.demo.repository;

import com.example.demo.entity.RepairOrder;
import com.example.demo.entity.RepairStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
public interface RepairOrderRepository extends JpaRepository<RepairOrder, Long> {
    long countByStatus(RepairStatus status);
    boolean existsByLicensePlateIgnoreCase(String licensePlate);
    Optional<RepairOrder> findByLicensePlateIgnoreCase(String licensePlate);
    boolean existsByLicensePlateIgnoreCaseAndIdNot(String licensePlate, Long id);

    List<RepairOrder> findByStatusAndCreatedAtBefore(RepairStatus status, LocalDateTime dateTime);
    long deleteByStatusAndCreatedAtBefore(RepairStatus status, LocalDateTime dateTime);
}
