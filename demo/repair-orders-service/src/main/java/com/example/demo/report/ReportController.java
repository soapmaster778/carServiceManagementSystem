package com.example.demo.report;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
public class ReportController {
    private final ReportService reports;
    private final CsvExportService csv;
    public ReportController(ReportService reports, CsvExportService csv) { this.reports = reports; this.csv = csv; }

    @GetMapping("/api/repair-orders/{id}/document.pdf")
    public ResponseEntity<byte[]> order(@PathVariable long id) {
        return pdf(reports.orderPdf(id), "order-" + id + ".pdf");
    }

    @GetMapping("/api/repair-orders/{id}/confirmation.pdf")
    public ResponseEntity<byte[]> confirmation(@PathVariable long id) {
        return pdf(reports.confirmationPdf(id), "confirmation-" + id + ".pdf");
    }

    @GetMapping("/api/admin/reports/orders.pdf")
    public ResponseEntity<byte[]> allOrders() { return pdf(reports.ordersPdf(), "orders.pdf"); }

    @GetMapping("/api/admin/reports/orders.csv")
    public ResponseEntity<StreamingResponseBody> csv() {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("orders.csv").build().toString())
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(csv::write);
    }

    @ExceptionHandler(ReportLimitException.class)
    public ResponseEntity<java.util.Map<String, String>> limit(ReportLimitException exception) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(java.util.Map.of("error", exception.getMessage()));
    }

    private ResponseEntity<byte[]> pdf(byte[] body, String name) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(name).build().toString())
                .body(body);
    }
}
