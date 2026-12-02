package com.example.demo.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

@Entity @Table(name = "audit_revision") @RevisionEntity(AuditRevisionListener.class)
@Getter @Setter
public class AuditRevision {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @RevisionNumber
    private int id;
    @RevisionTimestamp
    private long timestamp;
    @Column(name = "changed_by", nullable = false, length = 200)
    private String changedBy;
}
