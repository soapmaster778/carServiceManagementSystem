package com.example.demo.report;

import com.example.demo.entity.RepairOrder;
import com.example.demo.repository.RepairOrderRepository;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:lab12;DB_CLOSE_DELAY=-1", "repair.reports.max-orders=100"})
@AutoConfigureMockMvc
class ReportIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ReportService reports;
    @Autowired PdfRenderer renderer;
    @Autowired JdbcTemplate jdbc;
    @Autowired RepairOrderRepository orders;

    @Test
    void individualPdfContainsReadableUkrainianAndEmbeddedFont() throws Exception {
        byte[] bytes = mvc.perform(get("/api/repair-orders/1/document.pdf").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        try (var pdf = Loader.loadPDF(bytes)) {
            assertThat(new PDFTextStripper().getText(pdf)).contains("Дані замовлення", "Клієнт");
            var resources = pdf.getPage(0).getResources();
            assertThat(resources.getFontNames()).anySatisfy(name -> {
                try { assertThat(resources.getFont(name).isEmbedded()).isTrue(); }
                catch (Exception exception) { throw new AssertionError(exception); }
            });
        }
    }

    @Test
    void savedConfirmationRemainsUnchangedWhenOrderChanges() throws Exception {
        byte[] original = reports.confirmationPdf(1);
        var order = orders.findById(1L).orElseThrow();
        order.setIssueDescription("Новий опис після створення підтвердження");
        orders.saveAndFlush(order);
        PdfRenderer unusedRenderer = mock(PdfRenderer.class);
        var restartedService = new ReportService(orders, jdbc, unusedRenderer, "Europe/Kyiv", 100);
        assertThat(restartedService.confirmationPdf(1)).isEqualTo(original);
        verifyNoInteractions(unusedRenderer);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM repair_documents WHERE order_id=1", Long.class)).isEqualTo(1);
    }

    @Test
    void listPdfHasRepeatedHeaderAndPageNumbers() throws Exception {
        RepairOrder order = orders.findById(1L).orElseThrow();
        var lines = new ArrayList<PrintOrder>();
        for (int i = 0; i < 100; i++) lines.add(new PrintOrder(order, ZoneId.of("Europe/Kyiv")));
        byte[] bytes = renderer.render("orders.ftlh", Map.of("orders", lines, "count", lines.size(), "generated", "03.12.2026"));
        try (var pdf = Loader.loadPDF(bytes)) {
            assertThat(pdf.getNumberOfPages()).isGreaterThan(1);
            for (int i = 1; i <= pdf.getNumberOfPages(); i++) {
                var stripper = new PDFTextStripper(); stripper.setStartPage(i); stripper.setEndPage(i);
                assertThat(stripper.getText(pdf)).contains("Клієнт", "Сторінка " + i);
            }
        }
    }

    @Test
    void adminCsvStreamsAndManagerCannotAccessIt() throws Exception {
        mvc.perform(get("/api/admin/reports/orders.csv").with(user("manager").roles("MANAGER")))
                .andExpect(status().isForbidden());
        MvcResult pending = mvc.perform(get("/api/admin/reports/orders.csv").with(user("admin").roles("ADMIN")))
                .andExpect(request().asyncStarted()).andReturn();
        mvc.perform(asyncDispatch(pending)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("customerName")));
    }

    @Test
    void missingTemplateFailsAndReportLimitIsEnforced() {
        assertThatThrownBy(() -> renderer.render("missing.ftlh", Map.of())).isInstanceOf(IllegalStateException.class);
        var limited = new ReportService(orders, jdbc, renderer, "Europe/Kyiv", 1);
        assertThatThrownBy(limited::ordersPdf).isInstanceOf(ReportLimitException.class)
                .hasMessageContaining("PDF limit exceeded");
    }
}
