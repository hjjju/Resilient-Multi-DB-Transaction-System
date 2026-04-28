package com.example.resilient.retry.scheduler;

import com.example.resilient.audit.service.AuditLogService;
import com.example.resilient.point.service.PointService;
import com.example.resilient.retry.entity.RetryEvent;
import com.example.resilient.retry.service.RetryEventService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RetrySchedulerTest {

    @Mock
    private RetryEventService retryEventService;

    @Mock
    private PointService pointService;

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private RetryScheduler retryScheduler;

    @Test
    @DisplayName("지원하지 않는 targetType은 실패 처리된다")
    void unsupportedTargetTypeShouldBeMarkedFailure() {
        RetryEvent event = RetryEvent.builder()
                .id(99L)
                .targetType("UNKNOWN")
                .targetId(10L)
                .payload("payload")
                .errorMessage("old")
                .retryCount(0)
                .status("PENDING")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(retryEventService.findPendingEvents()).thenReturn(List.of(event));

        retryScheduler.retryPendingEvents();

        verify(retryEventService, never()).markSuccess(any());
        verify(retryEventService, times(1)).markFailure(eq(event), contains("Unsupported targetType"));
        verifyNoInteractions(pointService, auditLogService);
    }
}
