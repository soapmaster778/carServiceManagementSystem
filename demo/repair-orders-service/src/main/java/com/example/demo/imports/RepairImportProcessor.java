package com.example.demo.imports;

import com.example.demo.dto.RepairOrderDto;
import com.example.demo.entity.RepairOrder;
import com.example.demo.entity.RepairStatus;
import com.example.demo.repository.RepairOrderRepository;
import jakarta.validation.Validator;
import java.util.Locale;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Component
public class RepairImportProcessor implements ItemProcessor<RepairImportRow, RepairImportRow> {
    private final RepairOrderRepository orders;
    private final Validator validator;
    public RepairImportProcessor(RepairOrderRepository orders, Validator validator) { this.orders = orders; this.validator = validator; }

    @Override public RepairImportRow process(RepairImportRow source) {
        String plate = source.licensePlate().replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        RepairStatus status;
        try { status = RepairStatus.valueOf(source.status().strip().toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException exception) { throw new InvalidImportRowException(source.line(), "Unknown status: " + source.status()); }
        RepairImportRow row = new RepairImportRow(source.line(), source.customerName().strip(), source.phone().strip(),
                source.carBrand().strip(), source.carModel().strip(), plate, source.issueDescription().strip(), status.name());
        var dto = new RepairOrderDto(null, row.customerName(), row.phone(), row.carBrand(), row.carModel(),
                row.licensePlate(), row.issueDescription(), status, null);
        var violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            var violation = violations.iterator().next();
            throw new InvalidImportRowException(row.line(), violation.getPropertyPath() + ": " + violation.getMessage());
        }
        return orders.findByLicensePlateIgnoreCase(plate).filter(order -> unchanged(order, row, status)).isPresent() ? null : row;
    }

    private boolean unchanged(RepairOrder order, RepairImportRow row, RepairStatus status) {
        return order.getCustomerName().equals(row.customerName()) && order.getPhone().equals(row.phone())
                && order.getCarBrand().equals(row.carBrand()) && order.getCarModel().equals(row.carModel())
                && order.getIssueDescription().equals(row.issueDescription()) && order.getStatus() == status;
    }
}
