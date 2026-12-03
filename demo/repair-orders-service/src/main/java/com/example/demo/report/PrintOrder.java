package com.example.demo.report;

import com.example.demo.entity.RepairOrder;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import lombok.Getter;

@Getter
public class PrintOrder {
    private final long id;
    private final String customer;
    private final String phone;
    private final String car;
    private final String plate;
    private final String description;
    private final String status;
    private final String created;

    public PrintOrder(RepairOrder order, ZoneId zone) {
        id = order.getId();
        customer = order.getCustomerName();
        phone = order.getPhone();
        car = order.getCarBrand() + " " + order.getCarModel();
        plate = order.getLicensePlate();
        description = order.getIssueDescription();
        status = order.getStatus().name();
        created = order.getCreatedAt().atZone(zone).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm z"));
    }
}
