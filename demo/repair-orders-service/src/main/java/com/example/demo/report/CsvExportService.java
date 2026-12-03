package com.example.demo.report;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CsvExportService {
    private final JdbcTemplate jdbc;
    public CsvExportService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public void write(OutputStream output) throws IOException {
        var writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
        writer.write('\uFEFF');
        writer.write("id,customerName,phone,carBrand,carModel,licensePlate,issueDescription,status,createdAt\r\n");
        try {
            jdbc.query(connection -> {
                var statement = connection.prepareStatement("SELECT id, customer_name, phone, car_brand, car_model, license_plate, issue_description, status, created_at FROM repair_orders ORDER BY id");
                statement.setFetchSize(200);
                return statement;
            }, (ResultSetExtractor<Void>) rs -> {
                try {
                    while (rs.next()) {
                        for (int i = 1; i <= 9; i++) {
                            if (i > 1) writer.write(',');
                            writer.write(cell(rs.getString(i)));
                        }
                        writer.write("\r\n");
                    }
                    return null;
                } catch (IOException exception) { throw new UncheckedIOException(exception); }
            });
            writer.flush();
        } catch (UncheckedIOException exception) { throw exception.getCause(); }
    }

    private String cell(String value) {
        if (value == null) value = "";
        String trimmed = value.stripLeading();
        if (!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0) value = "'" + value;
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
