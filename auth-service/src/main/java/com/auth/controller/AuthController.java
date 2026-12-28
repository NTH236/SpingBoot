package com.auth.controller;

import com.auth.dto.ApiResponse;
import com.auth.dto.AuthResponse;
import com.auth.dto.LoginRequest;
import com.auth.dto.RegisterRequest;
import com.auth.dto.TokenValidationResponse;
import com.auth.entity.User;
import com.auth.repository.UserRepository;
import com.auth.security.JwtUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * Controller xử lý Xác thực và Quản lý Người dùng trong dịch vụ auth-service (Port 8081).
 * Hỗ trợ chuẩn endpoint /api/auth/** và alias /auth/** để tương thích hoàn toàn TH2-TH6.
 */
@RestController
@RequestMapping({"/api/auth", "/auth"})
@Tag(name = "Authentication Service", description = "Các API xác thực, cấp phát và kiểm tra JWT Token (SOA Service trên Port 8081)")
public class AuthController {

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public AuthController(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập", description = "Xác thực tài khoản (hỗ trợ mật khẩu thường, Base64 hoặc MD5) và cấp JWT Token.")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @RequestBody(required = false) LoginRequest request,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String userName,
            @RequestParam(required = false) String password) {

        String inputUser = (request != null && StringUtils.hasText(request.getUsername()))
                ? request.getUsername()
                : (StringUtils.hasText(username) ? username : userName);
        String inputPass = (request != null && StringUtils.hasText(request.getPassword()))
                ? request.getPassword()
                : password;

        if (!StringUtils.hasText(inputUser) || !StringUtils.hasText(inputPass)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Vui lòng nhập tên đăng nhập và mật khẩu."));
        }

        Optional<User> userOpt = userRepository.findByUsername(inputUser);
        if (userOpt.isEmpty() || !matchesPassword(userOpt.get().getPassword(), inputPass)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Invalid username or password"));
        }

        User user = userOpt.get();
        List<String> roles = parseRoles(user.getRole());
        String token = jwtUtil.generateToken(user.getUsername(), roles);

        user.setToken(token);
        userRepository.save(user);

        AuthResponse authResponse = AuthResponse.builder()
                .token(token)
                .type("Bearer")
                .username(user.getUsername())
                .roles(roles)
                .expiresInMs(jwtUtil.getExpirationMs())
                .build();

        return ResponseEntity.ok(ApiResponse.success(authResponse, "Login successful"));
    }

    @PostMapping("/register")
    @Operation(summary = "Đăng ký tài khoản", description = "Tạo mới tài khoản người dùng trong CSDL auth_db.")
    public ResponseEntity<ApiResponse<Map<String, Object>>> register(@RequestBody RegisterRequest request) {
        if (request == null || !StringUtils.hasText(request.getUsername()) || !StringUtils.hasText(request.getPassword())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Tên đăng nhập và mật khẩu không được để trống."));
        }

        if (userRepository.existsByUsername(request.getUsername())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ApiResponse.error(409, "Tên tài khoản đã tồn tại trên hệ thống."));
        }

        User user = User.builder()
                .username(request.getUsername().trim())
                .password(request.getPassword())
                .email(request.getEmail())
                .role("ROLE_USER")
                .build();
        User saved = userRepository.save(user);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", saved.getId());
        data.put("username", saved.getUsername());
        data.put("email", saved.getEmail());
        data.put("roles", parseRoles(saved.getRole()));

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(data, "Đăng ký tài khoản thành công."));
    }

    @GetMapping({"", "/validate"})
    @Operation(summary = "Xác thực Token (GET /api/auth/validate hoặc /auth theo đề TH2)")
    public ResponseEntity<ApiResponse<TokenValidationResponse>> validateTokenGet(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestParam(value = "token", required = false) String tokenParam) {
        return doValidate(authHeader, tokenParam);
    }

    @PostMapping({"", "/validate"})
    @Operation(summary = "Xác thực Token (POST /api/auth/validate hoặc /auth theo đề TH2)")
    public ResponseEntity<ApiResponse<TokenValidationResponse>> validateTokenPost(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody(required = false) Map<String, Object> body) {
        String bodyToken = (body != null && body.get("token") != null) ? body.get("token").toString() : null;
        return doValidate(authHeader, bodyToken);
    }

    @GetMapping("/me")
    @Operation(summary = "Lấy thông tin người dùng hiện tại từ Bearer Token")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCurrentUser(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Missing or invalid Authorization header"));
        }

        String token = authHeader.substring(7).trim();
        if (!jwtUtil.validateToken(token)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Token is expired or invalid"));
        }

        return ResponseEntity.ok(ApiResponse.success(Map.of(
                "username", jwtUtil.extractUsername(token),
                "roles", jwtUtil.extractRoles(token)
        ), "User details retrieved successfully"));
    }

    @GetMapping("/health")
    @Operation(summary = "Service Health Check")
    public ResponseEntity<ApiResponse<Map<String, String>>> health() {
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("status", "UP", "service", "auth-service", "port", "8081"),
                "Auth service is running"
        ));
    }

    private ResponseEntity<ApiResponse<TokenValidationResponse>> doValidate(String authHeader, String fallbackToken) {
        String token = null;
        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7).trim();
        } else if (StringUtils.hasText(fallbackToken)) {
            token = fallbackToken.trim();
        }

        if (!StringUtils.hasText(token) || !jwtUtil.validateToken(token)) {
            TokenValidationResponse invalid = TokenValidationResponse.builder()
                    .valid(false)
                    .message("Token is invalid, missing, or expired")
                    .build();
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(401, "Token verification failed", invalid));
        }

        TokenValidationResponse valid = TokenValidationResponse.builder()
                .valid(true)
                .username(jwtUtil.extractUsername(token))
                .roles(jwtUtil.extractRoles(token))
                .message("Token is valid")
                .build();
        return ResponseEntity.ok(ApiResponse.success(valid, "Token validated successfully"));
    }

    private List<String> parseRoles(String roleField) {
        if (!StringUtils.hasText(roleField)) {
            return List.of("ROLE_USER");
        }
        return Arrays.stream(roleField.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(r -> r.startsWith("ROLE_") ? r : "ROLE_" + r)
                .toList();
    }

    private boolean matchesPassword(String storedPlain, String provided) {
        if (storedPlain.equals(provided)) {
            return true;
        }
        // Hỗ trợ mật khẩu mã hóa Base64 từ client (TH2)
        String base64 = Base64.getEncoder().encodeToString(storedPlain.getBytes(StandardCharsets.UTF_8));
        if (base64.equals(provided)) {
            return true;
        }
        // Hỗ trợ mật khẩu mã hóa MD5 từ client (TH2)
        return md5Hex(storedPlain).equalsIgnoreCase(provided);
    }

    private String md5Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
