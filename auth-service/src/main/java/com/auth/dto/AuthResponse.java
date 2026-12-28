package com.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO trả về kết quả đăng nhập / xác thực chứa JWT Token (đồng bộ chuẩn SOA TH1-TH6).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthResponse {
    private String token;
    private String type;
    private String username;
    private List<String> roles;
    private long expiresInMs;
}
