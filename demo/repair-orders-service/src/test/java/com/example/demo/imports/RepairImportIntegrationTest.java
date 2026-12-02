package com.example.demo.imports;

import com.example.demo.repository.CustomerVehicleRepository;
import com.example.demo.repository.RepairOrderRepository;
import com.example.demo.repository.ServiceCustomerRepository;
import com.example.demo.entity.RepairOrder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:lab11;DB_CLOSE_DELAY=-1", "repair.import.chunk-size=2", "repair.import.skip-limit=5"})
@AutoConfigureMockMvc
class RepairImportIntegrationTest {
    @TempDir static Path directory;
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("repair.import.directory", () -> directory.toString());
    }
    @Autowired MockMvc mvc;
    @Autowired JobRepository jobs;
    @Autowired ObjectMapper json;
    @Autowired RepairOrderRepository orders;
    @Autowired ServiceCustomerRepository customers;
    @Autowired CustomerVehicleRepository vehicles;

    @Test
    void importsAuditsSkipsAndPreventsAccidentalDuplicates() throws Exception {
        String csv = "customerName,phone,carBrand,carModel,licensePlate,issueDescription,status\n"
                + "Imported Person,+380501234567,Toyota,Corolla,ZZ1234AA,Diagnostics,NEW\n"
                + "broken,row\n"
                + "Bad Client,bad,Ford,Focus,ZZ5678BB,Diagnostics,NEW\n";
        var file = csv(csv);
        String response = mvc.perform(multipart("/api/admin/repair-imports").file(file).with(user("admin").roles("ADMIN")))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(response).get("executionId").asLong();
        awaitCompletion(id);
        mvc.perform(get("/api/admin/repair-imports/{id}", id).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.write").value(1)).andExpect(jsonPath("$.skip").value(2));

        var order = orders.findByLicensePlateIgnoreCase("ZZ1234AA").orElseThrow();
        assertThat(order.getCreatedBy()).isEqualTo("batch:repair-import");
        assertThat(customers.findByPhone("+380501234567").orElseThrow().getCreatedBy()).isEqualTo("batch:repair-import");
        assertThat(vehicles.findByLicensePlate("ZZ1234AA").orElseThrow().getCreatedBy()).isEqualTo("batch:repair-import");
        mvc.perform(get("/api/admin/history/orders/{id}", order.getId()).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].author").value("batch:repair-import"))
                .andExpect(jsonPath("$[0].snapshot.phone").doesNotExist());
        mvc.perform(get("/api/admin/history/orders/{id}", order.getId()).with(user("person").roles("USER")))
                .andExpect(status().isForbidden());

        mvc.perform(multipart("/api/admin/repair-imports").file(file).with(user("admin").roles("ADMIN")))
                .andExpect(status().isConflict());
        String rerun = mvc.perform(multipart("/api/admin/repair-imports?rerun=true").file(file).with(user("admin").roles("ADMIN")))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        long secondId = json.readTree(rerun).get("executionId").asLong();
        awaitCompletion(secondId);
        mvc.perform(get("/api/admin/repair-imports/{id}", secondId).with(user("admin").roles("ADMIN")))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.write").value(0)).andExpect(jsonPath("$.filter").value(1));

        var updated = csv(csv.replace("Diagnostics,NEW", "Changed diagnostics,NEW"));
        String changed = mvc.perform(multipart("/api/admin/repair-imports").file(updated).with(user("admin").roles("ADMIN")))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        awaitCompletion(json.readTree(changed).get("executionId").asLong());
        var saved = orders.findByLicensePlateIgnoreCase("ZZ1234AA").orElseThrow();
        assertThat(saved.getId()).isEqualTo(order.getId());
        assertThat(saved.getIssueDescription()).isEqualTo("Changed diagnostics");
        assertThat(saved.getUpdatedBy()).isEqualTo("batch:repair-import");
        mvc.perform(get("/api/admin/history/orders/{id}", order.getId()).with(user("admin").roles("ADMIN")))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void rejectsUnsafeFilename() throws Exception {
        var file = new MockMultipartFile("file", "../orders.csv", "text/csv", "test".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/admin/repair-imports").file(file).with(user("admin").roles("ADMIN")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void recordsAuthenticatedAndSystemAuthors() {
        RepairOrder order = new RepairOrder();
        order.setCustomerName("Audit Customer");
        order.setPhone("+380501112233");
        order.setCarBrand("Toyota");
        order.setCarModel("Corolla");
        order.setLicensePlate("AA5555AA");
        order.setIssueDescription("Diagnostics");
        try {
            SecurityContextHolder.getContext().setAuthentication(
                    UsernamePasswordAuthenticationToken.authenticated("alice", null, java.util.List.of()));
            order = orders.saveAndFlush(order);
            assertThat(order.getCreatedBy()).isEqualTo("alice");
            assertThat(order.getCreatedAt()).isNotNull();
            SecurityContextHolder.clearContext();
            order.setIssueDescription("Updated diagnostics");
            order = orders.saveAndFlush(order);
            assertThat(order.getUpdatedBy()).isEqualTo("system");
            assertThat(order.getUpdatedAt()).isNotNull();
            assertThat(order.getCreatedBy()).isEqualTo("alice");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private MockMultipartFile csv(String content) {
        return new MockMultipartFile("file", "orders.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }

    private void awaitCompletion(long id) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(30));
        while (Instant.now().isBefore(deadline)) {
            var execution = jobs.getJobExecution(id);
            if (!execution.isRunning()) {
                assertThat(execution.getStatus().name()).isEqualTo("COMPLETED");
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Import did not complete in time");
    }
}
