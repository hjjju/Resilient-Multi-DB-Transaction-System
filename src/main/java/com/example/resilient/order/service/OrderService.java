package com.example.resilient.order.service;

import com.example.resilient.audit.service.AuditLogService;
import com.example.resilient.order.dto.CreateOrderRequest;
import com.example.resilient.order.dto.CreateOrderResponse;
import com.example.resilient.order.entity.Order;
import com.example.resilient.order.repository.OrderRepository;
import com.example.resilient.point.service.PointService;
import com.example.resilient.retry.service.RetryEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final PointService pointService;
    private final AuditLogService auditLogService;
    private final RetryEventService retryEventService;

    // 주문은 핵심 거래이므로 orderTransactionManager에서 독립적으로 커밋되어야 한다.
    @Transactional(transactionManager = "orderTransactionManager")
    public CreateOrderResponse createOrder(CreateOrderRequest request) {
        Order order = Order.builder()
                .orderNo(generateOrderNo())
                .customerId(request.getCustomerId())
                .productName(request.getProductName())
                .orderAmount(request.getOrderAmount())
                .status("CREATED")
                .createdAt(LocalDateTime.now())
                .build();

        Order saved = orderRepository.save(order);

        // 포인트/로그는 부가 기능이다. 실패해도 주문 롤백을 막기 위해 예외를 잡고 재처리 이벤트로 남긴다.
        try {
            pointService.savePoint(saved.getId(), saved.getCustomerId(), saved.getOrderAmount());
        } catch (Exception e) {
            retryEventService.saveEvent(
                    "POINT",
                    saved.getId(),
                    String.format("customerId=%d,orderAmount=%d", saved.getCustomerId(), saved.getOrderAmount()),
                    buildSafeErrorMessage(e)
            );
        }

        try {
            auditLogService.saveLog("ORDER", saved.getId(), "Order created: " + saved.getOrderNo());
        } catch (Exception e) {
            retryEventService.saveEvent(
                    "AUDIT_LOG",
                    saved.getId(),
                    "Order created log for orderNo=" + saved.getOrderNo(),
                    buildSafeErrorMessage(e)
            );
        }

        return CreateOrderResponse.builder()
                .orderId(saved.getId())
                .orderNo(saved.getOrderNo())
                .status(saved.getStatus())
                .build();
    }

    private String generateOrderNo() {
        return "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String buildSafeErrorMessage(Exception e) {
        if (e.getMessage() == null || e.getMessage().isBlank()) {
            return e.getClass().getSimpleName();
        }
        return e.getMessage();
    }
}
