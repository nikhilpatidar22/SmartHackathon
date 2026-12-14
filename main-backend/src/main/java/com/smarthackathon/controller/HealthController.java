package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.ErrorDetail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Public health endpoint used by local checks and deployment platforms.
 * Returns 503 when PostgreSQL is unreachable.
 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "main-backend");
        data.put("timestamp", Instant.now().toString());

        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            data.put("status", "UP");
            data.put("database", Map.of("status", "UP"));
            return ResponseEntity.ok(ApiResponse.success("Main backend is healthy", data));
        } catch (DataAccessException exception) {
            log.error("Health check failed: database is unreachable", exception);
            data.put("status", "DOWN");
            data.put("database", Map.of("status", "DOWN"));
            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(new ApiResponse<>(
                            false,
                            "Main backend is unhealthy",
                            data,
                            List.of(new ErrorDetail(
                                    "DATABASE_UNAVAILABLE",
                                    null,
                                    "PostgreSQL is not reachable"))));
        }
    }
}
