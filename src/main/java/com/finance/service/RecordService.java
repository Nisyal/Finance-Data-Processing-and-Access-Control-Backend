package com.finance.service;

import com.finance.model.FinancialRecord;
import com.finance.model.User;
import com.finance.repository.FinancialRecordRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.io.Reader;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class RecordService {

    private final FinancialRecordRepository recordRepository;
    private final MongoTemplate mongoTemplate;
    private final AuditLogService auditLogService;

    private static final List<String> VALID_TYPES = List.of("income", "expense");
    private static final List<String> VALID_CATEGORIES = List.of(
            "salary", "freelance", "investments", "business",
            "rental", "food", "transportation", "utilities",
            "entertainment", "healthcare", "education", "shopping",
            "travel", "insurance", "savings", "other"
    );

    // GET /api/records — with pagination, search, filters (same logic as recordController.getRecords)
    public Map<String, Object> getRecords(int page, int limit, String search, String type, String category, String sort) {
        Query query = new Query();

        if (type != null && !type.isEmpty()) {
            query.addCriteria(Criteria.where("type").is(type));
        }
        if (category != null && !category.isEmpty()) {
            query.addCriteria(Criteria.where("category").is(category));
        }
        if (search != null && !search.isEmpty()) {
            query.addCriteria(new Criteria().orOperator(
                    Criteria.where("description").regex(search, "i"),
                    Criteria.where("category").regex(search, "i")
            ));
        }

        long total = mongoTemplate.count(query, FinancialRecord.class);
        int totalPages = (int) Math.ceil((double) total / limit);
        int skip = (page - 1) * limit;

        // Parse sort string (e.g., "-date" means descending)
        Sort sortObj;
        if (sort.startsWith("-")) {
            sortObj = Sort.by(Sort.Direction.DESC, sort.substring(1));
        } else {
            sortObj = Sort.by(Sort.Direction.ASC, sort);
        }

        query.with(sortObj).skip(skip).limit(limit);
        List<FinancialRecord> records = mongoTemplate.find(query, FinancialRecord.class);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("page", page);
        meta.put("limit", limit);
        meta.put("total", total);
        meta.put("totalPages", totalPages);
        meta.put("hasNextPage", page < totalPages);
        meta.put("hasPrevPage", page > 1);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("data", Map.of("records", records));
        response.put("meta", meta);
        return response;
    }

    // GET /api/records/:id
    public Map<String, Object> getRecord(String id) {
        FinancialRecord record = recordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Record not found"));

        return Map.of("success", true, "data", record);
    }

    // POST /api/records
    public Map<String, Object> createRecord(FinancialRecord record, User user) {
        // Validate type
        if (!VALID_TYPES.contains(record.getType())) {
            throw new RuntimeException("Type is required and must be 'income' or 'expense'");
        }
        if (record.getAmount() == null || record.getAmount() < 0.01) {
            throw new RuntimeException("Amount must be at least 0.01");
        }

        record.setUser(user.getId());
        if (record.getDate() == null) {
            record.setDate(LocalDateTime.now());
        }
        if (record.getCategory() == null || !VALID_CATEGORIES.contains(record.getCategory())) {
            record.setCategory("other");
        }

        FinancialRecord saved = recordRepository.save(record);

        // Audit log
        auditLogService.createAuditLog(
                user,
                "RECORD_CREATED",
                "FinancialRecord",
                saved.getId(),
                String.format("Created %s record: $%.2f (%s)", saved.getType(), saved.getAmount(), saved.getCategory()),
                Map.of("amount", saved.getAmount(), "type", saved.getType(), "category", saved.getCategory())
        );

        return Map.of("success", true, "data", saved);
    }

    // PUT /api/records/:id
    public Map<String, Object> updateRecord(String id, FinancialRecord updates, User user) {
        FinancialRecord record = recordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Record not found"));

        if (!"admin".equals(user.getRole())) {
            throw new SecurityException("Not authorized");
        }

        if (updates.getAmount() != null) record.setAmount(updates.getAmount());
        if (updates.getType() != null) record.setType(updates.getType());
        if (updates.getCategory() != null) record.setCategory(updates.getCategory());
        if (updates.getDate() != null) record.setDate(updates.getDate());
        if (updates.getDescription() != null) record.setDescription(updates.getDescription());

        FinancialRecord saved = recordRepository.save(record);

        auditLogService.createAuditLog(
                user,
                "RECORD_UPDATED",
                "FinancialRecord",
                saved.getId(),
                String.format("Updated record to $%.2f (%s)", saved.getAmount(), saved.getCategory()),
                null
        );

        return Map.of("success", true, "data", saved);
    }

    // DELETE /api/records/:id
    public Map<String, Object> deleteRecord(String id, User user) {
        FinancialRecord record = recordRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Record not found"));

        if (!"admin".equals(user.getRole())) {
            throw new SecurityException("Not authorized");
        }

        recordRepository.deleteById(id);

        auditLogService.createAuditLog(
                user,
                "RECORD_DELETED",
                "FinancialRecord",
                record.getId(),
                String.format("Deleted %s record: $%.2f (%s)", record.getType(), record.getAmount(), record.getCategory()),
                Map.of("amount", record.getAmount(), "type", record.getType())
        );

        return Map.of("success", true, "data", Map.of());
    }

    // GET /api/records/export — CSV export
    public String exportCsv() {
        List<FinancialRecord> records = recordRepository.findAll(Sort.by(Sort.Direction.DESC, "date"));

        StringBuilder csvBuilder = new StringBuilder();
        csvBuilder.append("date,type,category,amount,description\n");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        for (FinancialRecord r : records) {
            String date = r.getDate() != null ? r.getDate().format(fmt) : "";
            String desc = (r.getDescription() != null ? r.getDescription() : "")
                    .replace(",", ";").replace("\"", "'");
            csvBuilder.append(String.format("%s,%s,%s,%.2f,\"%s\"\n",
                    date, r.getType(), r.getCategory(), r.getAmount(), desc));
        }

        return csvBuilder.toString();
    }

    // POST /api/records/import — CSV import
    public Map<String, Object> importCsv(MultipartFile file, User user) {
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("Please upload a CSV file");
        }

        List<FinancialRecord> results = new ArrayList<>();
        List<Map<String, Object>> errors = new ArrayList<>();
        int lineNum = 1;

        try (Reader reader = new InputStreamReader(file.getInputStream());
             CSVParser parser = new CSVParser(reader, CSVFormat.DEFAULT.withFirstRecordAsHeader())) {

            for (CSVRecord csvRecord : parser) {
                lineNum++;
                try {
                    double amount = Double.parseDouble(csvRecord.get("amount"));
                    if (amount <= 0) {
                        errors.add(Map.of("line", lineNum, "reason", "Invalid amount"));
                        continue;
                    }

                    String type = csvRecord.get("type");
                    if (!VALID_TYPES.contains(type)) {
                        errors.add(Map.of("line", lineNum, "reason", "Invalid type: " + type));
                        continue;
                    }

                    String category = csvRecord.get("category");
                    if (!VALID_CATEGORIES.contains(category)) {
                        category = "other";
                    }

                    String dateStr = csvRecord.isMapped("date") ? csvRecord.get("date") : null;
                    LocalDateTime date = (dateStr != null && !dateStr.isEmpty())
                            ? LocalDateTime.parse(dateStr + "T00:00:00")
                            : LocalDateTime.now();

                    String description = csvRecord.isMapped("description") ? csvRecord.get("description") : "";

                    FinancialRecord record = FinancialRecord.builder()
                            .user(user.getId())
                            .amount(amount)
                            .type(type)
                            .category(category)
                            .date(date)
                            .description(description)
                            .build();

                    results.add(record);
                } catch (Exception e) {
                    errors.add(Map.of("line", lineNum, "reason", e.getMessage()));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Error processing CSV file: " + e.getMessage());
        }

        int inserted = 0;
        if (!results.isEmpty()) {
            List<FinancialRecord> saved = recordRepository.saveAll(results);
            inserted = saved.size();
        }

        auditLogService.createAuditLog(
                user,
                "RECORD_IMPORTED",
                "FinancialRecord",
                null,
                String.format("Imported %d records from CSV", inserted),
                Map.of("total", results.size() + errors.size(), "inserted", inserted, "skipped", errors.size())
        );

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", results.size() + errors.size());
        data.put("inserted", inserted);
        data.put("skipped", errors.size());
        data.put("errors", errors.size() > 50 ? errors.subList(0, 50) : errors);

        return Map.of("success", true, "data", data);
    }
}
