package com.example.demo.service;

import com.example.demo.dto.RepairOrderDto;
import com.example.demo.exception.IdempotencyConflictException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

@Service
public class IdempotentOrderService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final RepairOrderService orders;
    private final ObjectMapper mapper;

    public IdempotentOrderService(JdbcTemplate jdbc, TransactionTemplate transaction,
                                  RepairOrderService orders, ObjectMapper mapper) {
        this.jdbc = jdbc; this.transaction = transaction; this.orders = orders; this.mapper = mapper;
    }

    public RepairOrderDto create(String userId, String key, RepairOrderDto request) {
        if (key == null) return orders.create(request);
        if (key.isBlank() || key.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key must contain 1 to 200 characters");
        }
        String hash = hash(mapper.writeValueAsString(request));
        try {
            return transaction.execute(status -> {
                jdbc.update("INSERT INTO idempotent_requests (user_id, request_key, request_hash) VALUES (?, ?, ?)", userId, key, hash);
                RepairOrderDto response = orders.create(request);
                jdbc.update("UPDATE idempotent_requests SET response_body = ? WHERE user_id = ? AND request_key = ?",
                        mapper.writeValueAsString(response), userId, key);
                return response;
            });
        } catch (DuplicateKeyException exception) {
            var stored = jdbc.query("SELECT request_hash, response_body FROM idempotent_requests WHERE user_id = ? AND request_key = ?",
                    (rs, row) -> new StoredResponse(rs.getString(1), rs.getString(2)), userId, key);
            if (stored.isEmpty()) throw exception;
            if (!stored.get(0).hash().equals(hash)) throw new IdempotencyConflictException();
            return mapper.readValue(stored.get(0).body(), RepairOrderDto.class);
        }
    }

    private String hash(String json) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private record StoredResponse(String hash, String body) { }
}
