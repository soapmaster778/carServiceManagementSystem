package com.example.demo.entity;

import jakarta.persistence.*;
import com.example.demo.audit.AuditableEntity;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "repair_orders")
@Audited
@Getter
@Setter
public class RepairOrder extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String customerName;

    @NotAudited
    @Column(nullable = false, length = 30)
    private String phone;

    @Column(nullable = false, length = 60)
    private String carBrand;

    @Column(nullable = false, length = 60)
    private String carModel;

    @Column(nullable = false, unique = true, length = 20)
    private String licensePlate;

    @Column(nullable = false, length = 1000)
    private String issueDescription;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RepairStatus status;

    @PrePersist
    void onCreate() {
        if (status == null) status = RepairStatus.NEW;
        if (getCreatedAt() == null) setCreatedAt(LocalDateTime.now());
    }
}
