package com.example.demo.entity;

import com.example.demo.audit.AuditableEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.envers.Audited;

@Entity @Table(name = "customer_vehicles") @Audited @Getter @Setter
public class CustomerVehicle extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true, length = 20) private String licensePlate;
    @Column(nullable = false, length = 60) private String brand;
    @Column(nullable = false, length = 60) private String model;
}
