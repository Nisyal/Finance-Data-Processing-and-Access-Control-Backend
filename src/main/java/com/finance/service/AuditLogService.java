package com.finance.service;

import com.finance.model.AuditLog;
import com.finance.model.User;
import com.finance.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLog createAuditLog(User admin, String actionType, String entity,
                                    String entityId, String details, Map<String, Object> metadata) {
        try {
            AuditLog log = AuditLog.builder()
                    .adminId(admin.getId())
                    .adminName(admin.getName() != null ? admin.getName() : "System")
                    .adminEmail(admin.getEmail())
                    .actionType(actionType)
                    .entity(entity)
                    .entityId(entityId)
                    .details(details)
                    .metadata(metadata)
                    .build();

            return auditLogRepository.save(log);
        } catch (Exception e) {
            System.err.println("Audit log error: " + e.getMessage());
            return null;
        }
    }
}
