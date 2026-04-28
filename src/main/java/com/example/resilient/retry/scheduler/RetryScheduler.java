package com.example.resilient.retry.scheduler;

import com.example.resilient.audit.service.AuditLogService;
import com.example.resilient.point.service.PointService;
import com.example.resilient.retry.entity.RetryEvent;
import com.example.resilient.retry.service.RetryEventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RetryScheduler {

    private final RetryEventService retryEventService;
    private final PointService pointService;
    private final AuditLogService auditLogService;

    @Scheduled(fixedDelay = 60000)
    public void retryPendingEvents() {
        List<RetryEvent> events = retryEventService.findPendingEvents();

        for (RetryEvent event : events) {
            try {
                if ("POINT".equals(event.getTargetType())) {
                    handlePointRetry(event);
                } else if ("AUDIT_LOG".equals(event.getTargetType())) {
                    handleAuditRetry(event);
                } else {
                    throw new IllegalArgumentException("Unsupported targetType: " + event.getTargetType());
                }
                retryEventService.markSuccess(event);
            } catch (Exception e) {
                retryEventService.markFailure(event, e.getMessage());
                log.warn(
                        "Retry failed. eventId={}, targetType={}, count={}, payload={}",
                        event.getId(),
                        event.getTargetType(),
                        event.getRetryCount(),
                        event.getPayload(),
                        e
                );
            }
        }
    }

    private void handlePointRetry(RetryEvent event) {
        // payload: customerId=1,orderAmount=100000
        String[] chunks = event.getPayload().split(",");
        Long customerId = Long.parseLong(chunks[0].split("=")[1]);
        Integer orderAmount = Integer.parseInt(chunks[1].split("=")[1]);
        pointService.savePoint(event.getTargetId(), customerId, orderAmount);
    }

    private void handleAuditRetry(RetryEvent event) {
        auditLogService.saveLog("ORDER", event.getTargetId(), event.getPayload());
    }
}
