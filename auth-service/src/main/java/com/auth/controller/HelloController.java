package com.auth.controller;

import com.auth.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/**
 * API "Hello World" của Bài Thực Hành 1, được bảo vệ bởi Middleware JwtAuthFilter theo yêu cầu Bài Thực Hành 2.
 */
@RestController
@Tag(name = "Hello API (TH1 + TH2)", description = "Endpoint Hello World bảo vệ bằng Middleware JwtAuthFilter")
public class HelloController {

    @GetMapping("/hello")
    @Operation(summary = "Hello World (Protected by JwtAuthFilter Middleware)",
               description = "Trả về Hello World sau khi đi qua Middleware xác thực JWT Bearer Token.")
    public ResponseEntity<ApiResponse<String>> hello(
            @RequestAttribute(value = "authenticatedUser", required = false) String username) {
        String displayUser = (username != null && !username.isBlank()) ? username : "Guest";
        return ResponseEntity.ok(ApiResponse.success("Hello World, " + displayUser + "!", "Authenticated successfully"));
    }
}
