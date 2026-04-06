package com.finance.service;

import com.finance.model.FinancialRecord;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.*;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final MongoTemplate mongoTemplate;

    // === GET /api/dashboard/summary ===
    // Exact same logic as dashboardController.getSummary
    public Map<String, Object> getSummary(String period) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startDate;

        switch (period) {
            case "7days":   startDate = now.minusDays(7); break;
            case "30days":  startDate = now.minusDays(30); break;
            case "3months": startDate = now.minusMonths(3).withDayOfMonth(1); break;
            case "1year":   startDate = now.minusYears(1).withDayOfMonth(1); break;
            case "6months":
            default:        startDate = now.minusMonths(6).withDayOfMonth(1); break;
        }

        // Aggregated totals by type
        Aggregation totalAgg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("date").gte(startDate)),
                Aggregation.group("type")
                        .sum("amount").as("total")
                        .count().as("count")
        );
        List<Document> totals = mongoTemplate.aggregate(totalAgg, "financialrecords", Document.class)
                .getMappedResults();

        double incomeTotal = 0, expenseTotal = 0;
        long incomeCount = 0, expenseCount = 0;
        for (Document d : totals) {
            if ("income".equals(d.getString("_id"))) {
                incomeTotal = d.getDouble("total") != null ? d.getDouble("total") : 0;
                incomeCount = d.getInteger("count", 0);
            } else if ("expense".equals(d.getString("_id"))) {
                expenseTotal = d.getDouble("total") != null ? d.getDouble("total") : 0;
                expenseCount = d.getInteger("count", 0);
            }
        }

        // Monthly trends
        Aggregation trendAgg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("date").gte(startDate)),
                Aggregation.project("amount", "type")
                        .andExpression("year(date)").as("year")
                        .andExpression("month(date)").as("month"),
                Aggregation.group("year", "month", "type")
                        .sum("amount").as("total"),
                Aggregation.sort(Sort.Direction.ASC, "_id.year", "_id.month")
        );
        List<Document> trendResults = mongoTemplate.aggregate(trendAgg, "financialrecords", Document.class)
                .getMappedResults();

        Map<String, Map<String, Object>> monthlyMap = new TreeMap<>();
        for (Document d : trendResults) {
            Document idDoc = d.get("_id", Document.class);
            String key = idDoc.getInteger("year") + "-" + String.format("%02d", idDoc.getInteger("month"));
            monthlyMap.putIfAbsent(key, new LinkedHashMap<>(Map.of("month", key, "income", 0.0, "expense", 0.0)));
            monthlyMap.get(key).put(idDoc.getString("type"), d.getDouble("total"));
        }

        // Category breakdown (expenses only)
        Aggregation catAgg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("date").gte(startDate).and("type").is("expense")),
                Aggregation.group("category")
                        .sum("amount").as("total")
                        .count().as("count"),
                Aggregation.sort(Sort.Direction.DESC, "total")
        );
        List<Document> catResults = mongoTemplate.aggregate(catAgg, "financialrecords", Document.class)
                .getMappedResults();

        List<Map<String, Object>> categoryBreakdown = new ArrayList<>();
        for (Document d : catResults) {
            categoryBreakdown.add(Map.of(
                    "name", d.getString("_id"),
                    "value", d.getDouble("total"),
                    "count", d.getInteger("count")
            ));
        }

        // Recent transactions
        Query recentQuery = new Query().with(Sort.by(Sort.Direction.DESC, "date")).limit(10);
        List<FinancialRecord> recentTransactions = mongoTemplate.find(recentQuery, FinancialRecord.class);

        // Previous period growth calculation
        long periodMs = java.time.Duration.between(startDate, now).toMillis();
        LocalDateTime prevStart = startDate.minusNanos(periodMs * 1_000_000);

        Aggregation prevAgg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("date").gte(prevStart).lt(startDate)),
                Aggregation.group("type").sum("amount").as("total")
        );
        List<Document> prevTotals = mongoTemplate.aggregate(prevAgg, "financialrecords", Document.class)
                .getMappedResults();

        double prevIncome = 0, prevExpense = 0;
        for (Document d : prevTotals) {
            if ("income".equals(d.getString("_id"))) prevIncome = d.getDouble("total") != null ? d.getDouble("total") : 0;
            if ("expense".equals(d.getString("_id"))) prevExpense = d.getDouble("total") != null ? d.getDouble("total") : 0;
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalIncome", incomeTotal);
        data.put("totalExpense", expenseTotal);
        data.put("netBalance", incomeTotal - expenseTotal);
        data.put("recordCount", incomeCount + expenseCount);
        data.put("incomeGrowth", calcGrowth(incomeTotal, prevIncome));
        data.put("expenseGrowth", calcGrowth(expenseTotal, prevExpense));
        data.put("monthlyTrends", new ArrayList<>(monthlyMap.values()));
        data.put("categoryBreakdown", categoryBreakdown);
        data.put("recentTransactions", recentTransactions);

        return Map.of("success", true, "data", data);
    }

    // === GET /api/dashboard/forecast ===
    // Exact same linear regression logic as dashboardController.getForecast
    public Map<String, Object> getForecast() {
        LocalDateTime startDate = LocalDateTime.now().minusMonths(12);

        Aggregation agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("date").gte(startDate)),
                Aggregation.project("amount", "type")
                        .andExpression("year(date)").as("year")
                        .andExpression("month(date)").as("month"),
                Aggregation.group("year", "month", "type")
                        .sum("amount").as("total"),
                Aggregation.sort(Sort.Direction.ASC, "_id.year", "_id.month")
        );

        List<Document> results = mongoTemplate.aggregate(agg, "financialrecords", Document.class)
                .getMappedResults();

        Map<String, Map<String, Object>> monthlyMap = new TreeMap<>();
        for (Document d : results) {
            Document idDoc = d.get("_id", Document.class);
            String key = idDoc.getInteger("year") + "-" + String.format("%02d", idDoc.getInteger("month"));
            monthlyMap.putIfAbsent(key, new LinkedHashMap<>(Map.of("month", key, "income", 0.0, "expense", 0.0)));
            monthlyMap.get(key).put(idDoc.getString("type"), d.getDouble("total"));
        }

        List<Map<String, Object>> history = new ArrayList<>(monthlyMap.values());

        if (history.size() < 2) {
            return Map.of("success", true, "data", Map.of(
                    "history", history,
                    "forecast", List.of(),
                    "model", Map.of("message", "Not enough data for forecasting (need at least 2 months)")
            ));
        }

        // Extract values for regression
        double[] incomeValues = history.stream().mapToDouble(h -> ((Number) h.get("income")).doubleValue()).toArray();
        double[] expenseValues = history.stream().mapToDouble(h -> ((Number) h.get("expense")).doubleValue()).toArray();

        double[] incomeModel = linearRegression(incomeValues);
        double[] expenseModel = linearRegression(expenseValues);

        // Project 3 months forward
        List<Map<String, Object>> forecast = new ArrayList<>();
        int n = history.size();
        for (int i = 0; i < 3; i++) {
            LocalDateTime futureDate = LocalDateTime.now().plusMonths(i + 1);
            String monthLabel = futureDate.getYear() + "-" + String.format("%02d", futureDate.getMonthValue());

            forecast.add(Map.of(
                    "month", monthLabel,
                    "income", Math.max(0, Math.round(incomeModel[0] * (n + i) + incomeModel[1])),
                    "expense", Math.max(0, Math.round(expenseModel[0] * (n + i) + expenseModel[1]))
            ));
        }

        return Map.of("success", true, "data", Map.of(
                "history", history,
                "forecast", forecast,
                "model", Map.of(
                        "incomeR2", Math.round(incomeModel[2] * 100.0) / 100.0,
                        "expenseR2", Math.round(expenseModel[2] * 100.0) / 100.0,
                        "incomeTrend", incomeModel[0] > 0 ? "increasing" : "decreasing",
                        "expenseTrend", expenseModel[0] > 0 ? "increasing" : "decreasing"
                )
        ));
    }

    // === GET /api/dashboard/by-category ===
    public Map<String, Object> getByCategory(String type) {
        Aggregation agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("type").is(type)),
                Aggregation.group("category")
                        .sum("amount").as("total")
                        .count().as("count")
                        .avg("amount").as("avgAmount"),
                Aggregation.sort(Sort.Direction.DESC, "total")
        );

        List<Document> results = mongoTemplate.aggregate(agg, "financialrecords", Document.class)
                .getMappedResults();

        List<Map<String, Object>> data = new ArrayList<>();
        for (Document d : results) {
            data.add(Map.of(
                    "category", d.getString("_id"),
                    "total", d.getDouble("total"),
                    "count", d.getInteger("count"),
                    "avgAmount", Math.round(d.getDouble("avgAmount") * 100.0) / 100.0
            ));
        }

        return Map.of("success", true, "data", data);
    }

    // === GET /api/dashboard/trends ===
    public Map<String, Object> getTrends(Integer year) {
        int targetYear = (year != null) ? year : LocalDateTime.now().getYear();
        LocalDateTime rangeStart = LocalDateTime.of(targetYear, 1, 1, 0, 0);
        LocalDateTime rangeEnd = LocalDateTime.of(targetYear, 12, 31, 23, 59, 59);

        Aggregation agg = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("date").gte(rangeStart).lte(rangeEnd)),
                Aggregation.project("amount", "type")
                        .andExpression("month(date)").as("month"),
                Aggregation.group("month", "type")
                        .sum("amount").as("total")
                        .count().as("count"),
                Aggregation.sort(Sort.Direction.ASC, "_id.month")
        );

        List<Document> pipeline = mongoTemplate.aggregate(agg, "financialrecords", Document.class)
                .getMappedResults();

        // Build a full 12-month scaffold
        Map<Integer, Map<String, Object>> months = new LinkedHashMap<>();
        for (int m = 1; m <= 12; m++) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("month", m);
            entry.put("income", 0.0);
            entry.put("expense", 0.0);
            entry.put("incomeCount", 0);
            entry.put("expenseCount", 0);
            months.put(m, entry);
        }

        for (Document d : pipeline) {
            Document idDoc = d.get("_id", Document.class);
            int month = idDoc.getInteger("month");
            String type = idDoc.getString("type");
            Map<String, Object> slot = months.get(month);
            slot.put(type, d.getDouble("total"));
            slot.put(type + "Count", d.getInteger("count"));
        }

        return Map.of("success", true, "data", Map.of(
                "year", targetYear,
                "trends", new ArrayList<>(months.values())
        ));
    }

    // === GET /api/dashboard/recent ===
    public Map<String, Object> getRecent(int limit) {
        int effectiveLimit = Math.min(limit, 50);
        Query query = new Query()
                .with(Sort.by(Sort.Direction.DESC, "date"))
                .limit(effectiveLimit);
        List<FinancialRecord> transactions = mongoTemplate.find(query, FinancialRecord.class);

        return Map.of("success", true, "data", transactions);
    }

    // === Linear Regression Helper (same formula as Node app) ===
    private double[] linearRegression(double[] values) {
        int n = values.length;
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;

        for (int i = 0; i < n; i++) {
            sumX += i;
            sumY += values[i];
            sumXY += i * values[i];
            sumX2 += i * i;
        }

        double slope = (n * sumXY - sumX * sumY) / (n * sumX2 - sumX * sumX);
        double intercept = (sumY - slope * sumX) / n;

        // R² calculation
        double meanY = sumY / n;
        double ssTotal = 0, ssResidual = 0;
        for (int i = 0; i < n; i++) {
            ssTotal += Math.pow(values[i] - meanY, 2);
            ssResidual += Math.pow(values[i] - (slope * i + intercept), 2);
        }
        double r2 = ssTotal == 0 ? 0 : 1 - ssResidual / ssTotal;

        return new double[]{slope, intercept, r2};
    }

    private int calcGrowth(double current, double previous) {
        if (previous == 0) return current > 0 ? 100 : 0;
        return (int) Math.round(((current - previous) / previous) * 100);
    }
}
