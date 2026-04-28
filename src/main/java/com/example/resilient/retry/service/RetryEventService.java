package com.example.resilient.retry.service;

import com.example.resilient.retry.entity.RetryEvent;
import com.example.resilient.retry.repository.RetryEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RetryEventService {

    private final RetryEventRepository retryEventRepository;

    // retry_events는 핵심 DB(order_db)에 둬서 부가 DB 장애 상황에서도 재처리 큐를 보존한다.
    @Transactional(transactionManager = "orderTransactionManager")
    public void saveEvent(String targetType, Long targetId, String payload, String errorMessage) {
        String safeErrorMessage = normalizeErrorMessage(errorMessage);
        RetryEvent event = RetryEvent.builder()
                .targetType(targetType)
                .targetId(targetId)
                .payload(payload)
                .errorMessage(safeErrorMessage)
                .retryCount(0)
                .status("PENDING")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        retryEventRepository.save(event);
    }

    @Transactional(transactionManager = "orderTransactionManager", readOnly = true)
    public List<RetryEvent> findPendingEvents() {
        return retryEventRepository.findByStatusOrderByCreatedAtAsc("PENDING");
    }

    @Transactional(transactionManager = "orderTransactionManager")
    public void markSuccess(RetryEvent event) {
        event.setStatus("SUCCESS");
        event.setUpdatedAt(LocalDateTime.now());
        retryEventRepository.save(event);
    }

    @Transactional(transactionManager = "orderTransactionManager")
    public void markFailure(RetryEvent event, String errorMessage) {
        event.setRetryCount(event.getRetryCount() + 1);
        event.setErrorMessage(normalizeErrorMessage(errorMessage));
        if (event.getRetryCount() >= 5) {
            event.setStatus("FAILED");
        }
        event.setUpdatedAt(LocalDateTime.now());
        retryEventRepository.save(event);
    }

    private String normalizeErrorMessage(String errorMessage) {
        if (errorMessage == null || errorMessage.isBlank()) {
            return "UnknownException";
        }
        return errorMessage;
    }
}
