package com.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Điểm khởi chạy của Dịch vụ Xác thực người dùng (Auth Service).
 * Chạy độc lập trên cổng 8081 theo kiến trúc SOA (đồng bộ TH1-TH6).
 */
@SpringBootApplication
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
