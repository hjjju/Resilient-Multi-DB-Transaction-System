package com.example.resilient.order.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateOrderRequest {

    @NotNull
    private Long customerId;

    @NotBlank
    private String productName;

    @NotNull
    @Min(1)
    private Integer orderAmount;
}
