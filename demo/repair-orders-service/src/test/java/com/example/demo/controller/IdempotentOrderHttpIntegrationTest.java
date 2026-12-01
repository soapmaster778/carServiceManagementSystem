package com.example.demo.controller;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class IdempotentOrderHttpIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test void duplicatePostReplays201AndOriginalBody() throws Exception {
        String key = UUID.randomUUID().toString();
        String body = """
                {"customerName":"Client","phone":"+380501112233","carBrand":"Toyota",
                 "carModel":"Corolla","licensePlate":"ID9999AA","issueDescription":"Diagnostics","status":"NEW"}
                """;
        var first = mvc.perform(post("/api/repair-orders").with(user("alice").roles("MANAGER"))
                        .header("Idempotency-Key", key).contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn();
        var second = mvc.perform(post("/api/repair-orders").with(user("alice").roles("MANAGER"))
                        .header("Idempotency-Key", key).contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn();
        assertThat(second.getResponse().getContentAsString()).isEqualTo(first.getResponse().getContentAsString());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM repair_orders WHERE license_plate = ?", Integer.class, "ID9999AA")).isEqualTo(1);
        mvc.perform(post("/api/repair-orders").with(user("alice").roles("MANAGER"))
                        .header("Idempotency-Key", key).contentType("application/json").content(body.replace("Client", "Another")))
                .andExpect(status().isConflict());
    }
}
