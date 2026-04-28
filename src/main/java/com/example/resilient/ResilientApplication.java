package com.example.resilient;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class ResilientApplication {

    public static void main(String[] args) {
        SpringApplication.run(ResilientApplication.class, args);
    }
}
