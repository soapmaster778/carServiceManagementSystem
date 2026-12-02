package com.example.demo.entity;

import com.example.demo.audit.AuditableEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.envers.Audited;

@Entity @Table(name = "service_customers") @Audited @Getter @Setter
public class ServiceCustomer extends AuditableEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true, length = 30) private String phone;
    @Column(nullable = false, length = 100) private String name;
}
