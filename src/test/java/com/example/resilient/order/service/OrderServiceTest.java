package com.example.resilient.order.service;

import com.example.resilient.audit.service.AuditLogService;
import com.example.resilient.order.dto.CreateOrderRequest;
import com.example.resilient.order.dto.CreateOrderResponse;
import com.example.resilient.order.entity.Order;
import com.example.resilient.order.repository.OrderRepository;
import com.example.resilient.point.service.PointService;
import com.example.resilient.retry.service.RetryEventService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PointService pointService;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private RetryEventService retryEventService;

    @InjectMocks
    private OrderService orderService;

    private CreateOrderRequest request;

    @BeforeEach
    void setUp() {
        request = new CreateOrderRequest();
        request.setCustomerId(1L);
        request.setProductName("Keyboard");
        request.setOrderAmount(100000);

        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(10L);
            return order;
        });
    }

    @Test
    @DisplayName("주문 생성 성공 테스트")
    void createOrderSuccess() {
        CreateOrderResponse response = orderService.createOrder(request);

        assertThat(response.getOrderId()).isEqualTo(10L);
        assertThat(response.getStatus()).isEqualTo("CREATED");
        verify(orderRepository, times(1)).save(any(Order.class));
        verify(pointService, times(1)).savePoint(10L, 1L, 100000);
        verify(auditLogService, times(1)).saveLog(eq("ORDER"), eq(10L), contains("Order created"));
        verify(retryEventService, never()).saveEvent(anyString(), anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("포인트 저장 실패 시 주문은 성공하는 테스트")
    void createOrderPointFailButOrderSuccess() {
        doThrow(new RuntimeException("point-db down"))
                .when(pointService).savePoint(anyLong(), anyLong(), anyInt());

        CreateOrderResponse response = orderService.createOrder(request);

        assertThat(response.getOrderId()).isEqualTo(10L);
        verify(orderRepository, times(1)).save(any(Order.class));
        verify(auditLogService, times(1)).saveLog(eq("ORDER"), eq(10L), contains("Order created"));
        verify(retryEventService, times(1))
                .saveEvent(eq("POINT"), eq(10L), contains("customerId=1"), contains("point-db down"));
    }

    @Test
    @DisplayName("로그 저장 실패 시 주문은 성공하는 테스트")
    void createOrderLogFailButOrderSuccess() {
        doThrow(new RuntimeException("log-db down"))
                .when(auditLogService).saveLog(anyString(), anyLong(), anyString());

        CreateOrderResponse response = orderService.createOrder(request);

        assertThat(response.getOrderId()).isEqualTo(10L);
        verify(orderRepository, times(1)).save(any(Order.class));
        verify(pointService, times(1)).savePoint(10L, 1L, 100000);
        verify(retryEventService, times(1))
                .saveEvent(eq("AUDIT_LOG"), eq(10L), contains("Order created log"), contains("log-db down"));
    }

    @Test
    @DisplayName("부가 작업 실패 시 RetryEvent가 저장되는 테스트")
    void retryEventStoredWhenAncillaryTaskFails() {
        doThrow(new RuntimeException("point-db down"))
                .when(pointService).savePoint(anyLong(), anyLong(), anyInt());
        doThrow(new RuntimeException("log-db down"))
                .when(auditLogService).saveLog(anyString(), anyLong(), anyString());

        orderService.createOrder(request);

        ArgumentCaptor<String> targetTypeCaptor = ArgumentCaptor.forClass(String.class);
        verify(retryEventService, times(2))
                .saveEvent(targetTypeCaptor.capture(), eq(10L), anyString(), anyString());

        assertThat(targetTypeCaptor.getAllValues()).containsExactlyInAnyOrder("POINT", "AUDIT_LOG");
    }

    @Test
    @DisplayName("예외 메시지가 null이어도 주문은 성공하고 RetryEvent가 저장되는 테스트")
    void createOrderSuccessEvenWhenExceptionMessageIsNull() {
        doThrow(new RuntimeException((String) null))
                .when(pointService).savePoint(anyLong(), anyLong(), anyInt());

        CreateOrderResponse response = orderService.createOrder(request);

        assertThat(response.getOrderId()).isEqualTo(10L);
        verify(retryEventService, times(1))
                .saveEvent(eq("POINT"), eq(10L), anyString(), eq("RuntimeException"));
    }
}
