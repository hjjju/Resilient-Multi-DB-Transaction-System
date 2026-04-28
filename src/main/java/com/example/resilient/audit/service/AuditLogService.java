package com.example.resilient.audit.service;

import com.example.resilient.audit.entity.AuditLog;
import com.example.resilient.audit.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    @Transactional(transactionManager = "logTransactionManager")
    public void saveLog(String targetType, Long targetId, String message) {
        AuditLog auditLog = AuditLog.builder()
                .targetType(targetType)
                .targetId(targetId)
                .message(message)
                .createdAt(LocalDateTime.now())
                .build();

        auditLogRepository.save(auditLog);
    }
}
