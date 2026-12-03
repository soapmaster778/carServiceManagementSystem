package com.example.demo.report;

import com.example.demo.entity.RepairOrder;
import com.example.demo.exception.RepairOrderNotFoundException;
import com.example.demo.repository.RepairOrderRepository;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private final RepairOrderRepository orders;
    private final JdbcTemplate jdbc;
    private final PdfRenderer renderer;
    private final ZoneId zone;
    private final int maxOrders;

    public ReportService(RepairOrderRepository orders, JdbcTemplate jdbc, PdfRenderer renderer,
                         @Value("${repair.reports.timezone:Europe/Kyiv}") String zone,
                         @Value("${repair.reports.max-orders:500}") int maxOrders) {
        if (maxOrders < 1 || maxOrders == Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid report limit");
        this.orders = orders; this.jdbc = jdbc; this.renderer = renderer;
        this.zone = ZoneId.of(zone); this.maxOrders = maxOrders;
    }

    @Transactional(readOnly = true)
    public byte[] orderPdf(long id) {
        return renderOrder(findOrder(id), "Дані замовлення");
    }

    @Transactional
    public byte[] confirmationPdf(long id) {
        var locked = jdbc.queryForList("SELECT id FROM repair_orders WHERE id = ? FOR UPDATE", Long.class, id);
        if (locked.isEmpty()) throw new RepairOrderNotFoundException(id);
        var saved = jdbc.query("SELECT pdf_content FROM repair_documents WHERE order_id = ?",
                (rs, row) -> rs.getBytes(1), id);
        if (!saved.isEmpty()) return saved.get(0);
        byte[] pdf = renderOrder(findOrder(id), "Підтвердження прийому замовлення");
        jdbc.update("INSERT INTO repair_documents(order_id, pdf_content) VALUES (?, ?)", id, pdf);
        return pdf;
    }

    @Transactional(readOnly = true)
    public byte[] ordersPdf() {
        var page = orders.findAll(PageRequest.of(0, maxOrders + 1, Sort.by("id")));
        if (page.getContent().size() > maxOrders)
            throw new ReportLimitException("PDF limit exceeded: " + maxOrders + " orders. Use CSV export for larger lists.");
        var rows = page.getContent().stream().map(order -> new PrintOrder(order, zone)).toList();
        return renderer.render("orders.ftlh", Map.of("orders", rows, "count", rows.size(), "generated", now()));
    }

    private RepairOrder findOrder(long id) {
        return orders.findById(id).orElseThrow(() -> new RepairOrderNotFoundException(id));
    }

    private byte[] renderOrder(RepairOrder order, String title) {
        return renderer.render("order.ftlh", Map.of("title", title, "order", new PrintOrder(order, zone), "generated", now(), "total", 1));
    }

    private String now() {
        return ZonedDateTime.now(zone).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm z"));
    }
}
