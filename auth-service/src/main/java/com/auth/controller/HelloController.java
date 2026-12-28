package com.auth.controller;

import com.auth.dto.ApiResponse;
import com.auth.security.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * API "Hello World" của Bài Thực Hành 1 được bảo vệ bởi JWT theo yêu cầu Bài Thực Hành 2.
 */
@RestController
@Tag(name = "Hello API (TH1 + TH2)", description = "Endpoint Hello World bảo vệ bằng JWT Token")
public class HelloController {

    private final JwtUtil jwtUtil;

    public HelloController(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @GetMapping("/hello")
    @Operation(summary = "Hello World (Protected by JWT)", description = "Trả về Hello World sau khi xác thực JWT Bearer Token.")
    public ResponseEntity<ApiResponse<String>> hello(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Missing or invalid Authorization header"));
        }
        String token = authHeader.substring(7).trim();
        if (!jwtUtil.validateToken(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Invalid or expired token"));
        }
        String username = jwtUtil.extractUsername(token);
        return ResponseEntity.ok(ApiResponse.success("Hello World, " + username + "!", "Authenticated successfully"));
    }
}
