package com.finance.repository;

import com.finance.model.FinancialRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface FinancialRecordRepository extends MongoRepository<FinancialRecord, String> {
    Page<FinancialRecord> findByTypeAndCategory(String type, String category, Pageable pageable);
    Page<FinancialRecord> findByType(String type, Pageable pageable);
    Page<FinancialRecord> findByCategory(String category, Pageable pageable);
    
    List<FinancialRecord> findByDateBetween(LocalDateTime startDate, LocalDateTime endDate);
    List<FinancialRecord> findTop10ByOrderByDateDesc();
}
