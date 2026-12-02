package com.example.demo.audit;

import com.example.demo.entity.CustomerVehicle;
import com.example.demo.entity.RepairOrder;
import com.example.demo.entity.ServiceCustomer;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/history")
public class AuditHistoryController {
    private final EntityManager entityManager;
    public AuditHistoryController(EntityManager entityManager) { this.entityManager = entityManager; }

    @GetMapping("/{type}/{id}")
    @Transactional(readOnly = true)
    public List<HistoryEntry> history(@PathVariable String type, @PathVariable Long id) {
        Class<?> entity = switch (type) {
            case "orders" -> RepairOrder.class;
            case "customers" -> ServiceCustomer.class;
            case "vehicles" -> CustomerVehicle.class;
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown entity type");
        };
        @SuppressWarnings("unchecked")
        List<Object[]> rows = AuditReaderFactory.get(entityManager).createQuery()
                .forRevisionsOfEntity(entity, false, true)
                .add(AuditEntity.id().eq(id)).addOrder(AuditEntity.revisionNumber().asc()).getResultList();
        return rows.stream().map(row -> {
            AuditRevision rev = (AuditRevision) row[1];
            return new HistoryEntry(rev.getId(), Instant.ofEpochMilli(rev.getTimestamp()),
                    rev.getChangedBy(), ((RevisionType) row[2]).name(), row[0]);
        }).toList();
    }

    public record HistoryEntry(int revision, Instant time, String author, String operation, Object snapshot) { }
}
