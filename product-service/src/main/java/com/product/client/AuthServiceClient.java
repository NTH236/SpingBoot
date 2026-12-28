package com.product.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.product.client.dto.TokenValidationResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Client giao tiếp liên dịch vụ (Inter-Service REST Client).
 * product-service sử dụng client này để gọi qua giao thức HTTP REST tới auth-service
 * (mặc định tại http://localhost:8081/api/auth/validate) nhằm kiểm tra tính hợp lệ của JWT Token.
 */
@Service
public class AuthServiceClient {

    private final RestClient restClient;
    private final String authServiceUrl;
    private final String validateEndpoint;
    private final ObjectMapper objectMapper;

    public AuthServiceClient(
            @Value("${auth.service.url:http://localhost:8081}") String authServiceUrl,
            @Value("${auth.service.validate-endpoint:/api/auth/validate}") String validateEndpoint,
            ObjectMapper objectMapper) {
        this.authServiceUrl = authServiceUrl;
        this.validateEndpoint = validateEndpoint;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl(authServiceUrl)
                .build();
    }

    /**
     * Gửi yêu cầu HTTP GET tới auth-service để kiểm tra token.
     * Tự động hỗ trợ cả phản hồi chuẩn ApiResponse (có wrapper "data") và phản hồi JSON trực tiếp.
     */
    public TokenValidationResponse validateToken(String token) {
        try {
            String rawJson = restClient.get()
                    .uri(validateEndpoint)
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                        // Nhận 401 hoặc 400 khi token không hợp lệ
                    })
                    .body(String.class);

            if (rawJson == null || rawJson.isBlank()) {
                return TokenValidationResponse.builder()
                        .valid(false)
                        .message("Phản hồi rỗng từ Auth Service.")
                        .build();
            }

            JsonNode root = objectMapper.readTree(rawJson);
            JsonNode payload = root.has("data") && !root.get("data").isNull() ? root.get("data") : root;
            return objectMapper.treeToValue(payload, TokenValidationResponse.class);
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.BadRequest e) {
            return TokenValidationResponse.builder()
                    .valid(false)
                    .username(null)
                    .message("Token không hợp lệ hoặc đã hết hạn.")
                    .build();
        } catch (ResourceAccessException e) {
            throw new AuthServiceUnavailableException(
                    "Không thể kết nối tới Auth Service tại " + authServiceUrl + ". Vui lòng kiểm tra cổng 8081.", e);
        } catch (Exception e) {
            return TokenValidationResponse.builder()
                    .valid(false)
                    .username(null)
                    .message("Xác thực thất bại: " + e.getMessage())
                    .build();
        }
    }

    public static class AuthServiceUnavailableException extends RuntimeException {
        public AuthServiceUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
