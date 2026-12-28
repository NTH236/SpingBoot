package com.auth;

import com.auth.dto.LoginRequest;
import com.auth.dto.RegisterRequest;
import com.auth.security.JwtAuthFilter;
import com.auth.security.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm thử tích hợp cho AuthController, JwtAuthFilter Middleware & HelloController trong auth-service (Port 8081).
 */
@SpringBootTest
public class AuthControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JwtAuthFilter jwtAuthFilter;

    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(jwtAuthFilter)
                .build();
    }

    @Test
    @DisplayName("Đăng nhập thành công qua /api/auth/login với tài khoản admin (200 OK)")
    void testLoginSuccessApiPath() throws Exception {
        LoginRequest loginRequest = new LoginRequest("admin", "admin123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.type").value("Bearer"))
                .andExpect(jsonPath("$.data.username").value("admin"));
    }

    @Test
    @DisplayName("Đăng nhập tương thích ngược qua /auth/login với mật khẩu Base64 (TH2)")
    void testLoginWithBase64Password() throws Exception {
        String encoded = Base64.getEncoder().encodeToString("123456".getBytes(StandardCharsets.UTF_8));
        String body = "{\"userName\":\"hoang\",\"password\":\"" + encoded + "\"}";

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.username").value("hoang"));
    }

    @Test
    @DisplayName("Đăng nhập thất bại khi sai mật khẩu (401 Unauthorized)")
    void testLoginFailure() throws Exception {
        LoginRequest loginRequest = new LoginRequest("hoang", "wrongpass");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Đăng ký tài khoản mới thành công (POST /api/auth/register - 201 Created)")
    void testRegisterSuccess() throws Exception {
        RegisterRequest registerRequest = new RegisterRequest("testuser_" + System.currentTimeMillis(), "password123", "test@soa.com");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.username").value(registerRequest.getUsername()));
    }

    @Test
    @DisplayName("Kiểm tra Inter-Service API xác thực token hợp lệ (GET /api/auth/validate & GET /auth - 200 OK)")
    void testValidateTokenValid() throws Exception {
        String token = jwtUtil.generateToken("hoang", List.of("ROLE_ADMIN", "ROLE_USER"));

        mockMvc.perform(get("/api/auth/validate")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.username").value("hoang"));

        // Kiểm tra đúng đường dẫn đề TH2: GET /auth
        mockMvc.perform(get("/auth")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.username").value("hoang"));
    }

    @Test
    @DisplayName("Kiểm tra Inter-Service API từ chối token không hợp lệ (GET /api/auth/validate - 401)")
    void testValidateTokenInvalid() throws Exception {
        mockMvc.perform(get("/api/auth/validate")
                        .header("Authorization", "Bearer invalid-token-string"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.data.valid").value(false));
    }

    @Test
    @DisplayName("Kiểm tra Hello World (TH1+TH2) yêu cầu JWT")
    void testHelloEndpointProtected() throws Exception {
        mockMvc.perform(get("/hello"))
                .andExpect(status().isUnauthorized());

        String token = jwtUtil.generateToken("admin", List.of("ROLE_ADMIN"));
        mockMvc.perform(get("/hello").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("Hello World, admin!"));
    }

    @Test
    @DisplayName("Kiểm tra Health Check công khai (/api/auth/health)")
    void testHealthEndpoint() throws Exception {
        mockMvc.perform(get("/api/auth/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.port").value("8081"));
    }
}
