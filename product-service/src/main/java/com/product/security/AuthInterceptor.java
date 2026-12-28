package com.product.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.product.client.AuthServiceClient;
import com.product.client.AuthServiceClient.AuthServiceUnavailableException;
import com.product.client.dto.TokenValidationResponse;
import com.product.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Interceptor bảo vệ các endpoint của product-service (Port 8082).
 * Thực hiện gọi liên dịch vụ sang auth-service (Port 8081) qua AuthServiceClient để xác thực Bearer Token.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final AuthServiceClient authServiceClient;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(AuthServiceClient authServiceClient, ObjectMapper objectMapper) {
        this.authServiceClient = authServiceClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();

            try {
                TokenValidationResponse validationResponse = authServiceClient.validateToken(token);

                if (validationResponse != null && validationResponse.isValid()) {
                    request.setAttribute("authenticatedUser", validationResponse.getUsername());
                    request.setAttribute("authenticatedRoles", validationResponse.getRoles());
                    return true;
                }
            } catch (AuthServiceUnavailableException e) {
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                response.setCharacterEncoding("UTF-8");
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.error(503, e.getMessage())));
                return false;
            }
        }

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(
                ApiResponse.error(401, "Missing or invalid Authorization header. A valid Bearer token is required.")));
        return false;
    }
}
