package com.finance.controller;

import com.finance.model.FinancialRecord;
import com.finance.model.User;
import com.finance.service.RecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/records")
@RequiredArgsConstructor
public class RecordController {

    private final RecordService recordService;

    // GET /api/records — list with pagination, filters, search
    @GetMapping
    public ResponseEntity<?> getRecords(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int limit,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "-date") String sort
    ) {
        return ResponseEntity.ok(recordService.getRecords(page, limit, search, type, category, sort));
    }

    // GET /api/records/export — CSV export
    @GetMapping("/export")
    public ResponseEntity<String> exportCsv() {
        String csv = recordService.exportCsv();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=financial_records.csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    // POST /api/records/import — CSV import (Admin only)
    @PostMapping("/import")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> importCsv(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal User user
    ) {
        try {
            return ResponseEntity.ok(recordService.importCsv(file, user));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", Map.of("message", e.getMessage())
            ));
        }
    }

    // GET /api/records/:id — single record
    @GetMapping("/{id}")
    public ResponseEntity<?> getRecord(@PathVariable String id) {
        try {
            return ResponseEntity.ok(recordService.getRecord(id));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "success", false,
                    "error", Map.of("message", e.getMessage())
            ));
        }
    }

    // POST /api/records — create record (Admin only)
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> createRecord(
            @RequestBody FinancialRecord record,
            @AuthenticationPrincipal User user
    ) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(recordService.createRecord(record, user));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of(
                    "success", false,
                    "error", Map.of("message", e.getMessage())
            ));
        }
    }

    // PUT /api/records/:id — update record (Admin only)
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateRecord(
            @PathVariable String id,
            @RequestBody FinancialRecord updates,
            @AuthenticationPrincipal User user
    ) {
        try {
            return ResponseEntity.ok(recordService.updateRecord(id, updates, user));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "error", Map.of("message", e.getMessage())
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "success", false,
                    "error", Map.of("message", e.getMessage())
            ));
        }
    }

    // DELETE /api/records/:id — delete record (Admin only)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> deleteRecord(
            @PathVariable String id,
            @AuthenticationPrincipal User user
    ) {
        try {
            return ResponseEntity.ok(recordService.deleteRecord(id, user));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "error", Map.of("message", e.getMessage())
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    "success", false,
                    "error", Map.of("message", e.getMessage())
            ));
        }
    }
}
