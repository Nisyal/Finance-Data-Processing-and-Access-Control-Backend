package com.finance.service;

import com.finance.model.AuditLog;
import com.finance.model.User;
import com.finance.repository.AuditLogRepository;
import com.finance.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditLogService auditLogService;
    private final MongoTemplate mongoTemplate;

    private static final List<String> VALID_ROLES = List.of("viewer", "analyst", "admin");
    private static final List<String> VALID_STATUSES = List.of("active", "suspended");

    // GET /api/users — list users with pagination & search
    public Map<String, Object> getUsers(int page, int limit, String search, String role) {
        Query query = new Query();

        if (role != null && !role.isEmpty()) {
            query.addCriteria(Criteria.where("role").is(role));
        }
        if (search != null && !search.isEmpty()) {
            query.addCriteria(new Criteria().orOperator(
                    Criteria.where("name").regex(search, "i"),
                    Criteria.where("email").regex(search, "i")
            ));
        }

        long total = mongoTemplate.count(query, User.class);
        int totalPages = (int) Math.ceil((double) total / limit);
        int skip = (page - 1) * limit;

        query.with(Sort.by(Sort.Direction.DESC, "createdAt")).skip(skip).limit(limit);

        // Exclude password field from response
        query.fields().exclude("password");
        List<User> users = mongoTemplate.find(query, User.class);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("page", page);
        meta.put("limit", limit);
        meta.put("total", total);
        meta.put("totalPages", totalPages);
        meta.put("hasNextPage", page < totalPages);
        meta.put("hasPrevPage", page > 1);

        return Map.of("success", true, "data", Map.of("users", users), "meta", meta);
    }

    // GET /api/users/:id
    public Map<String, Object> getUser(String id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Map<String, Object> userData = new LinkedHashMap<>();
        userData.put("_id", user.getId());
        userData.put("name", user.getName());
        userData.put("email", user.getEmail());
        userData.put("role", user.getRole());
        userData.put("status", user.getStatus());
        userData.put("createdAt", user.getCreatedAt());

        return Map.of("success", true, "data", userData);
    }

    // PUT /api/users/:id — update user role and/or status
    public Map<String, Object> updateUser(String id, String role, String status, User admin) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.getId().equals(admin.getId())) {
            throw new RuntimeException("Cannot modify your own account via this endpoint");
        }

        List<String> changes = new ArrayList<>();

        if (role != null && VALID_ROLES.contains(role)) {
            changes.add("role: " + user.getRole() + " → " + role);
            user.setRole(role);
        }
        if (status != null && VALID_STATUSES.contains(status)) {
            changes.add("status: " + user.getStatus() + " → " + status);
            user.setStatus(status);
        }

        userRepository.save(user);

        auditLogService.createAuditLog(
                admin,
                "USER_ROLE_CHANGED",
                "User",
                user.getId(),
                "Updated " + user.getName() + ": " + String.join(", ", changes),
                Map.of("role", user.getRole(), "status", user.getStatus())
        );

        return Map.of("success", true, "data", Map.of(
                "_id", user.getId(),
                "name", user.getName(),
                "email", user.getEmail(),
                "role", user.getRole(),
                "status", user.getStatus()
        ));
    }

    // DELETE /api/users/:id
    public Map<String, Object> deleteUser(String id, User admin) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.getId().equals(admin.getId())) {
            throw new RuntimeException("Cannot delete your own account");
        }

        userRepository.deleteById(id);

        auditLogService.createAuditLog(
                admin,
                "USER_STATUS_CHANGED",
                "User",
                user.getId(),
                "Deleted user " + user.getName() + " (" + user.getEmail() + ")",
                Map.of("deletedUser", user.getName())
        );

        return Map.of("success", true, "data", Map.of());
    }

    // PATCH /api/users/:id/role
    public Map<String, Object> updateRole(String id, String role, User admin) {
        if (!VALID_ROLES.contains(role)) {
            throw new RuntimeException("Invalid role. Must be one of: " + String.join(", ", VALID_ROLES));
        }

        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.getId().equals(admin.getId())) {
            throw new RuntimeException("Cannot change your own role");
        }

        String oldRole = user.getRole();
        user.setRole(role);
        userRepository.save(user);

        auditLogService.createAuditLog(
                admin,
                "USER_ROLE_CHANGED",
                "User",
                user.getId(),
                "Changed role of " + user.getName() + " from '" + oldRole + "' to '" + role + "'",
                Map.of("oldRole", oldRole, "newRole", role, "targetUser", user.getName())
        );

        return Map.of("success", true, "data", Map.of(
                "_id", user.getId(),
                "name", user.getName(),
                "email", user.getEmail(),
                "role", user.getRole(),
                "status", user.getStatus()
        ));
    }

    // PATCH /api/users/:id/status — toggle active/suspended
    public Map<String, Object> toggleStatus(String id, User admin) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (user.getId().equals(admin.getId())) {
            throw new RuntimeException("Cannot change your own status");
        }

        String oldStatus = user.getStatus();
        user.setStatus("active".equals(user.getStatus()) ? "suspended" : "active");
        userRepository.save(user);

        auditLogService.createAuditLog(
                admin,
                "USER_STATUS_CHANGED",
                "User",
                user.getId(),
                "Changed status of " + user.getName() + " from '" + oldStatus + "' to '" + user.getStatus() + "'",
                Map.of("oldStatus", oldStatus, "newStatus", user.getStatus(), "targetUser", user.getName())
        );

        return Map.of("success", true, "data", Map.of(
                "_id", user.getId(),
                "name", user.getName(),
                "email", user.getEmail(),
                "role", user.getRole(),
                "status", user.getStatus()
        ));
    }

    // GET /api/audit — paginated audit logs
    public Map<String, Object> getAuditLogs(int page, int limit, String actionType, String entity) {
        Query query = new Query();

        if (actionType != null && !actionType.isEmpty()) {
            query.addCriteria(Criteria.where("actionType").is(actionType));
        }
        if (entity != null && !entity.isEmpty()) {
            query.addCriteria(Criteria.where("entity").is(entity));
        }

        long total = mongoTemplate.count(query, AuditLog.class);
        int totalPages = (int) Math.ceil((double) total / limit);
        int skip = (page - 1) * limit;

        query.with(Sort.by(Sort.Direction.DESC, "timestamp")).skip(skip).limit(limit);
        List<AuditLog> logs = mongoTemplate.find(query, AuditLog.class);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("page", page);
        meta.put("limit", limit);
        meta.put("total", total);
        meta.put("totalPages", totalPages);
        meta.put("hasNextPage", page < totalPages);
        meta.put("hasPrevPage", page > 1);

        return Map.of("success", true, "data", Map.of("logs", logs), "meta", meta);
    }
}
