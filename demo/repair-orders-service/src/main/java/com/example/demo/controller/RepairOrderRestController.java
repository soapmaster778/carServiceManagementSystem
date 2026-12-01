package com.example.demo.controller;

import com.example.demo.annotation.CurrentUsername;
import com.example.demo.dto.RepairOrderDto;
import com.example.demo.service.RepairOrderService;
import com.example.demo.service.IdempotentOrderService;
import org.springframework.security.core.Authentication;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import com.example.demo.annotation.CreatedPost;

@RestController
@RequestMapping("/api/repair-orders")
@RequiredArgsConstructor
public class RepairOrderRestController {
    private final RepairOrderService service;
    private final IdempotentOrderService idempotentOrderService;

    @GetMapping
    public List<RepairOrderDto> findAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public RepairOrderDto findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @CreatedPost
    public RepairOrderDto create(
            @Valid @RequestBody RepairOrderDto dto,
            @RequestHeader(value = "Idempotency-Key", required = false) String key,
            Authentication authentication) {
        return idempotentOrderService.create(authentication.getName(), key, dto);
    }

    @PutMapping("/{id}")
    public RepairOrderDto update(@PathVariable Long id, @Valid @RequestBody RepairOrderDto dto) {
        return service.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @GetMapping("/current-operator")
    public Map<String, String> currentOperator(
            @CurrentUsername String username) {

        return Map.of("username", username);
    }
}
