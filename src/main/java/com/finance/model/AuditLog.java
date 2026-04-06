package com.finance.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "auditlogs")
public class AuditLog {
    
    @Id
    private String id;
    
    private String adminId;
    private String adminName;
    private String adminEmail;

    private String actionType;
    private String entity;
    private String entityId;
    
    private String details;
    
    private Map<String, Object> metadata;

    @CreatedDate
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}
