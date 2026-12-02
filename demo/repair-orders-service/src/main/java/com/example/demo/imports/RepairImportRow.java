package com.example.demo.imports;

public record RepairImportRow(int line, String customerName, String phone, String carBrand,
                              String carModel, String licensePlate, String issueDescription, String status) { }
