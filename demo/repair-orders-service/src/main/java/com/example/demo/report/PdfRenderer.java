package com.example.demo.report;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import freemarker.template.Configuration;
import freemarker.template.TemplateExceptionHandler;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringWriter;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class PdfRenderer {
    private final Configuration templates;
    private final byte[] font;

    public PdfRenderer() throws Exception {
        var resource = new ClassPathResource("reports/fonts/DejaVuSans.ttf");
        if (!resource.exists()) throw new IllegalStateException("Report font is missing: " + resource.getPath());
        try (var input = resource.getInputStream()) { font = input.readAllBytes(); }
        if (font.length == 0) throw new IllegalStateException("Report font is empty");
        templates = new Configuration(Configuration.VERSION_2_3_32);
        templates.setClassLoaderForTemplateLoading(getClass().getClassLoader(), "reports");
        templates.setDefaultEncoding("UTF-8");
        templates.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        templates.setLogTemplateExceptions(false);
    }

    public byte[] render(String name, Map<String, Object> data) {
        try {
            var html = new StringWriter();
            templates.getTemplate(name).process(data, html);
            var output = new ByteArrayOutputStream();
            var builder = new PdfRendererBuilder();
            builder.useFont(() -> new ByteArrayInputStream(font), "DejaVu Sans");
            builder.withHtmlContent(html.toString(), null);
            builder.toStream(output);
            builder.run();
            return output.toByteArray();
        } catch (Exception exception) {
            throw new IllegalStateException("Не вдалося створити PDF-звіт", exception);
        }
    }
}
