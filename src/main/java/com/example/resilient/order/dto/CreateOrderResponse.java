package com.example.resilient.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class CreateOrderResponse {
    private Long orderId;
    private String orderNo;
    private String status;
}
