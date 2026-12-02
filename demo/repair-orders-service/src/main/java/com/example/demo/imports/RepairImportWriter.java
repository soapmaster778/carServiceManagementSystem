package com.example.demo.imports;

import com.example.demo.entity.CustomerVehicle;
import com.example.demo.entity.RepairOrder;
import com.example.demo.entity.RepairStatus;
import com.example.demo.entity.ServiceCustomer;
import com.example.demo.repository.CustomerVehicleRepository;
import com.example.demo.repository.RepairOrderRepository;
import com.example.demo.repository.ServiceCustomerRepository;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.stereotype.Component;

@Component
public class RepairImportWriter implements ItemWriter<RepairImportRow> {
    private final RepairOrderRepository orders;
    private final ServiceCustomerRepository customers;
    private final CustomerVehicleRepository vehicles;
    public RepairImportWriter(RepairOrderRepository orders, ServiceCustomerRepository customers, CustomerVehicleRepository vehicles) {
        this.orders = orders; this.customers = customers; this.vehicles = vehicles;
    }

    @Override public void write(Chunk<? extends RepairImportRow> chunk) {
        for (RepairImportRow row : chunk) {
            ServiceCustomer customer = customers.findByPhone(row.phone()).orElseGet(ServiceCustomer::new);
            customer.setPhone(row.phone()); customer.setName(row.customerName()); customers.save(customer);
            CustomerVehicle vehicle = vehicles.findByLicensePlate(row.licensePlate()).orElseGet(CustomerVehicle::new);
            vehicle.setLicensePlate(row.licensePlate()); vehicle.setBrand(row.carBrand()); vehicle.setModel(row.carModel()); vehicles.save(vehicle);
            RepairOrder order = orders.findByLicensePlateIgnoreCase(row.licensePlate()).orElseGet(RepairOrder::new);
            order.setCustomerName(row.customerName()); order.setPhone(row.phone()); order.setCarBrand(row.carBrand());
            order.setCarModel(row.carModel()); order.setLicensePlate(row.licensePlate());
            order.setIssueDescription(row.issueDescription()); order.setStatus(RepairStatus.valueOf(row.status()));
            orders.save(order);
        }
    }
}
