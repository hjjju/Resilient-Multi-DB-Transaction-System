package com.example.resilient.retry.repository;

import com.example.resilient.retry.entity.RetryEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RetryEventRepository extends JpaRepository<RetryEvent, Long> {

    List<RetryEvent> findByStatusOrderByCreatedAtAsc(String status);
}
