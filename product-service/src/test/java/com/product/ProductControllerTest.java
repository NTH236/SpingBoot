package com.product;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.product.client.AuthServiceClient;
import com.product.client.AuthServiceClient.AuthServiceUnavailableException;
import com.product.client.dto.TokenValidationResponse;
import com.product.dto.ProductDto;
import com.product.dto.StockUpdateRequest;
import com.product.entity.Product;
import com.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm thử tích hợp toàn diện cho Dịch vụ Quản lý Sản phẩm (Product Service - Port 8082).
 */
@SpringBootTest
public class ProductControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    private MockMvc mockMvc;

    @Autowired
    private ProductRepository productRepository;

    @MockBean
    private AuthServiceClient authServiceClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final String validToken = "Bearer test-valid-jwt-token";

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        productRepository.deleteAll();

        when(authServiceClient.validateToken("test-valid-jwt-token"))
                .thenReturn(TokenValidationResponse.builder()
                        .valid(true)
                        .username("admin")
                        .roles(List.of("ROLE_ADMIN"))
                        .message("Token hợp lệ")
                        .build());
    }

    @Test
    @DisplayName("Chặn truy cập khi không có Bearer Token (401 Unauthorized)")
    void testAccessDeniedWithoutToken() throws Exception {
        mockMvc.perform(get("/products"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Health check công khai không cần Token (GET /products/health - 200 OK)")
    void testHealthPublic() throws Exception {
        mockMvc.perform(get("/products/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.port").value("8082"));
    }

    @Test
    @DisplayName("Xử lý khi Auth Service không khả dụng (503 Service Unavailable)")
    void testAuthServiceUnavailable() throws Exception {
        when(authServiceClient.validateToken(anyString()))
                .thenThrow(new AuthServiceUnavailableException("Cannot connect to Auth Service", null));

        mockMvc.perform(get("/products")
                        .header("Authorization", validToken))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503));
    }

    @Test
    @DisplayName("Thêm mới sản phẩm kèm giá vốn costPrice (POST /products - 201 Created)")
    void testCreateProductSuccess() throws Exception {
        ProductDto newProduct = ProductDto.builder()
                .name("Laptop Dell XPS 15")
                .description("Laptop chuyên nghiệp cho lập trình viên")
                .price(new BigDecimal("1500.00"))
                .costPrice(new BigDecimal("1100.00"))
                .quantity(10)
                .category("Laptops")
                .build();

        mockMvc.perform(post("/products")
                        .header("Authorization", validToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newProduct)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.name").value("Laptop Dell XPS 15"))
                .andExpect(jsonPath("$.data.costPrice").value(1100.00))
                .andExpect(jsonPath("$.data.quantity").value(10))
                .andExpect(jsonPath("$.data.stockQuantity").value(10))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty());
    }

    @Test
    @DisplayName("Lấy danh sách sản phẩm và trừ/hoàn tồn kho (GET, deduct-stock, restore-stock)")
    void testGetAndStockOperations() throws Exception {
        Product saved = productRepository.save(Product.builder()
                .name("Bàn phím cơ Keychron")
                .description("Bàn phím không dây")
                .price(new BigDecimal("180.00"))
                .costPrice(new BigDecimal("110.00"))
                .quantity(25)
                .category("Accessories")
                .build());

        mockMvc.perform(get("/products")
                        .header("Authorization", validToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].name").value("Bàn phím cơ Keychron"));

        mockMvc.perform(put("/products/" + saved.getId() + "/deduct-stock")
                        .header("Authorization", validToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockUpdateRequest(5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(20))
                .andExpect(jsonPath("$.data.stockQuantity").value(20));

        mockMvc.perform(put("/products/" + saved.getId() + "/restore-stock")
                        .header("Authorization", validToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new StockUpdateRequest(5))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(25));
    }

    @Test
    @DisplayName("Cập nhật và xóa sản phẩm (PUT & DELETE /products/{id})")
    void testUpdateAndDeleteProduct() throws Exception {
        Product saved = productRepository.save(Product.builder()
                .name("Chuột Logitech MX Master 3S")
                .description("Chuột công thái học")
                .price(new BigDecimal("99.00"))
                .costPrice(new BigDecimal("60.00"))
                .quantity(15)
                .build());

        ProductDto updateDetails = ProductDto.builder()
                .quantity(8)
                .build();

        mockMvc.perform(put("/products/" + saved.getId())
                        .header("Authorization", validToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDetails)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Chuột Logitech MX Master 3S"))
                .andExpect(jsonPath("$.data.quantity").value(8));

        mockMvc.perform(delete("/products/" + saved.getId())
                        .header("Authorization", validToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200));

        mockMvc.perform(get("/products/" + saved.getId())
                        .header("Authorization", validToken))
                .andExpect(status().isNotFound());
    }
}
