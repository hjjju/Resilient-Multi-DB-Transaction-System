package com.example.resilient.point.service;

import com.example.resilient.point.entity.PointHistory;
import com.example.resilient.point.repository.PointHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PointService {

    private final PointHistoryRepository pointHistoryRepository;

    @Transactional(transactionManager = "pointTransactionManager")
    public void savePoint(Long orderId, Long customerId, Integer orderAmount) {
        int pointAmount = Math.max(1, orderAmount / 100); // 1% 포인트 적립

        PointHistory pointHistory = PointHistory.builder()
                .orderId(orderId)
                .customerId(customerId)
                .pointAmount(pointAmount)
                .status("EARNED")
                .createdAt(LocalDateTime.now())
                .build();

        pointHistoryRepository.save(pointHistory);
    }
}
