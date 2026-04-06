package com.finance.controller;

import com.finance.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    // GET /api/dashboard/summary — analyst & admin only
    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ANALYST', 'ADMIN')")
    public ResponseEntity<?> getSummary(@RequestParam(defaultValue = "6months") String period) {
        return ResponseEntity.ok(dashboardService.getSummary(period));
    }

    // GET /api/dashboard/forecast — analyst & admin only
    @GetMapping("/forecast")
    @PreAuthorize("hasAnyRole('ANALYST', 'ADMIN')")
    public ResponseEntity<?> getForecast() {
        return ResponseEntity.ok(dashboardService.getForecast());
    }

    // GET /api/dashboard/by-category — viewer, analyst, admin
    @GetMapping("/by-category")
    @PreAuthorize("hasAnyRole('VIEWER', 'ANALYST', 'ADMIN')")
    public ResponseEntity<?> getByCategory(@RequestParam(defaultValue = "expense") String type) {
        return ResponseEntity.ok(dashboardService.getByCategory(type));
    }

    // GET /api/dashboard/trends — viewer, analyst, admin
    @GetMapping("/trends")
    @PreAuthorize("hasAnyRole('VIEWER', 'ANALYST', 'ADMIN')")
    public ResponseEntity<?> getTrends(@RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(dashboardService.getTrends(year));
    }

    // GET /api/dashboard/recent — viewer, analyst, admin
    @GetMapping("/recent")
    @PreAuthorize("hasAnyRole('VIEWER', 'ANALYST', 'ADMIN')")
    public ResponseEntity<?> getRecent(@RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(dashboardService.getRecent(limit));
    }
}
