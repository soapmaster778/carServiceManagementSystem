package com.example.demo.report;

import com.example.demo.RepairOrdersServiceApplication;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

class ConfirmationRestartTest {
    @TempDir Path directory;

    @Test
    void documentIsRetrievedFromDatabaseAfterApplicationRestart() {
        String db = "jdbc:h2:file:" + directory.resolve("reports").toAbsolutePath().toString().replace('\\', '/');
        byte[] original;
        try (ConfigurableApplicationContext first = start(db)) {
            original = first.getBean(ReportService.class).confirmationPdf(1);
        }
        try (ConfigurableApplicationContext second = start(db)) {
            var jdbc = second.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
            jdbc.update("UPDATE repair_orders SET issue_description = 'Changed after restart' WHERE id = 1");
            assertThat(second.getBean(ReportService.class).confirmationPdf(1)).isEqualTo(original);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM repair_documents", Long.class)).isEqualTo(1);
        }
    }

    private ConfigurableApplicationContext start(String db) {
        return new SpringApplicationBuilder(RepairOrdersServiceApplication.class).run(
                "--server.port=0", "--spring.datasource.url=" + db,
                "--spring.quartz.auto-startup=false", "--messaging.rabbit.enabled=false",
                "--spring.rabbitmq.listener.simple.auto-startup=false", "--scheduling.order-monitor.enabled=false");
    }
}
