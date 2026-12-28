package com.product;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Điểm khởi chạy của Dịch vụ Quản lý Sản phẩm (Product Management Service).
 * Chạy độc lập trên cổng 8082 theo kiến trúc SOA (đồng bộ TH1-TH6).
 */
@SpringBootApplication
public class ProductServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProductServiceApplication.class, args);
    }
}
