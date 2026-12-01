package com.example.demo.repairinfo;

public class RepairCatalogCircuitOpenException extends RuntimeException {
    public RepairCatalogCircuitOpenException(Throwable cause) {
        super("Repair catalog circuit is open; please try again later", cause);
    }
}
