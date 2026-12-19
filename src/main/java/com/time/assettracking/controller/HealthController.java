package com.time.assettracking.controller;

import io.swagger.v3.oas.annotations.Hidden;
import java.util.Map;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
public class HealthController {
    private final MongoTemplate mongo;

    public HealthController(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @GetMapping("/")
    public Map<String, String> root() {
        return Map.of(
                "service", "Internal Asset Tracking Management System API",
                "health", "/api/health",
                "swagger", "/swagger-ui.html");
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        boolean dbConnected;
        try {
            mongo.executeCommand("{ ping: 1 }");
            dbConnected = true;
        } catch (Exception e) {
            dbConnected = false;
        }
        return Map.of("status", "ok", "dbConnected", dbConnected);
    }
}
