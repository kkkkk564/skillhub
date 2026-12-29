package com.skillhub.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class HealthController {

    private final JdbcTemplate jdbc;

    public HealthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 探活：顺带验证数据库连通性，数据库不可达时返回 503。 */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        boolean dbOk;
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            dbOk = true;
        } catch (Exception ex) {
            dbOk = false;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", dbOk);
        body.put("status", dbOk ? "ok" : "degraded");
        body.put("db", dbOk ? "ok" : "down");
        body.put("version", "1.0.0");
        return ResponseEntity.status(dbOk ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}