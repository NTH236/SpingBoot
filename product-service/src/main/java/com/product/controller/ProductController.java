package com.product.controller;

import com.product.dto.ApiResponse;
import com.product.dto.ProductDto;
import com.product.dto.StockUpdateRequest;
import com.product.entity.Product;
import com.product.repository.ProductRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * Controller xử lý RESTful API cho Dịch vụ Quản lý Sản phẩm (Product Service - Port 8082).
 * Bảo vệ bởi AuthInterceptor thông qua giao tiếp liên dịch vụ với Auth Service (Port 8081).
 * Phản hồi chuẩn hóa bằng ApiResponse<T> đồng bộ TH3-TH6.
 */
@RestController
@RequestMapping("/products")
@Tag(name = "Product Management Service", description = "Các API quản lý sản phẩm và tồn kho (SOA Service trên Port 8082)")
public class ProductController {

    private final ProductRepository productRepository;

    public ProductController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách tất cả sản phẩm")
    public ResponseEntity<ApiResponse<List<ProductDto>>> getAllProducts() {
        List<ProductDto> products = productRepository.findAll().stream()
                .map(this::toDto)
                .toList();
        return ResponseEntity.ok(ApiResponse.success(products, "Fetched all products successfully"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy thông tin chi tiết một sản phẩm theo ID")
    public ResponseEntity<ApiResponse<ProductDto>> getProductById(
            @Parameter(description = "Mã ID sản phẩm cần tìm", required = true)
            @PathVariable Long id) {
        return productRepository.findById(id)
                .map(product -> ResponseEntity.ok(ApiResponse.success(toDto(product), "Product details retrieved successfully")))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Product not found with id: " + id)));
    }

    @PostMapping
    @Operation(summary = "Thêm một sản phẩm mới")
    public ResponseEntity<ApiResponse<ProductDto>> createProduct(
            @RequestBody ProductDto dto,
            @RequestAttribute(value = "authenticatedUser", required = false) String currentUser) {

        if (dto.getName() == null || dto.getName().trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Tên sản phẩm không được để trống."));
        }
        if (dto.getPrice() == null || dto.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Giá sản phẩm phải lớn hơn 0."));
        }
        if (dto.getQuantity() == null || dto.getQuantity() < 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Số lượng sản phẩm không hợp lệ."));
        }

        BigDecimal resolvedCost = dto.getCostPrice() != null
                ? dto.getCostPrice()
                : dto.getPrice().multiply(new BigDecimal("0.70")).setScale(2, RoundingMode.HALF_UP);

        Product product = Product.builder()
                .name(dto.getName().trim())
                .description(dto.getDescription())
                .price(dto.getPrice())
                .costPrice(resolvedCost)
                .quantity(dto.getQuantity())
                .category(dto.getCategory())
                .build();

        Product saved = productRepository.save(product);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(toDto(saved), "Product created successfully"));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật thông tin sản phẩm (hỗ trợ cập nhật từng phần)")
    public ResponseEntity<ApiResponse<ProductDto>> updateProduct(
            @Parameter(description = "Mã ID sản phẩm cần cập nhật", required = true)
            @PathVariable Long id,
            @RequestBody ProductDto dto) {

        return productRepository.findById(id)
                .map(existing -> {
                    if (dto.getName() != null && !dto.getName().trim().isEmpty()) {
                        existing.setName(dto.getName().trim());
                    }
                    if (dto.getDescription() != null) {
                        existing.setDescription(dto.getDescription());
                    }
                    if (dto.getPrice() != null) {
                        existing.setPrice(dto.getPrice());
                    }
                    if (dto.getCostPrice() != null) {
                        existing.setCostPrice(dto.getCostPrice());
                    }
                    if (dto.getQuantity() != null) {
                        existing.setQuantity(dto.getQuantity());
                    }
                    if (dto.getCategory() != null) {
                        existing.setCategory(dto.getCategory());
                    }

                    Product updated = productRepository.save(existing);
                    return ResponseEntity.ok(ApiResponse.success(toDto(updated), "Product updated successfully"));
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Product not found with id: " + id)));
    }

    @PutMapping("/{id}/deduct-stock")
    @Operation(summary = "Trừ tồn kho sản phẩm (Dùng khi tạo đơn hàng từ Order Service)")
    public ResponseEntity<ApiResponse<ProductDto>> deductStock(
            @PathVariable Long id,
            @RequestBody(required = false) StockUpdateRequest request,
            @RequestParam(name = "quantity", required = false) Integer queryQuantity) {

        int qty = (request != null && request.getQuantity() != null)
                ? request.getQuantity()
                : (queryQuantity != null ? queryQuantity : 1);

        if (qty <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Quantity must be greater than zero"));
        }

        return productRepository.findById(id)
                .map(product -> {
                    if (product.getQuantity() < qty) {
                        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                                .body(ApiResponse.<ProductDto>error(400, String.format(
                                        "Product '%s' (ID: %d) only has %d items in stock, but %d requested",
                                        product.getName(), id, product.getQuantity(), qty)));
                    }
                    product.setQuantity(product.getQuantity() - qty);
                    Product saved = productRepository.save(product);
                    return ResponseEntity.ok(ApiResponse.success(toDto(saved), "Stock deducted successfully"));
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Product not found with id: " + id)));
    }

    @PutMapping("/{id}/restore-stock")
    @Operation(summary = "Hoàn trả tồn kho sản phẩm (Dùng khi hủy đơn / xóa mặt hàng)")
    public ResponseEntity<ApiResponse<ProductDto>> restoreStock(
            @PathVariable Long id,
            @RequestBody(required = false) StockUpdateRequest request,
            @RequestParam(name = "quantity", required = false) Integer queryQuantity) {

        int qty = (request != null && request.getQuantity() != null)
                ? request.getQuantity()
                : (queryQuantity != null ? queryQuantity : 1);

        if (qty <= 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(400, "Quantity must be greater than zero"));
        }

        return productRepository.findById(id)
                .map(product -> {
                    product.setQuantity(product.getQuantity() + qty);
                    Product saved = productRepository.save(product);
                    return ResponseEntity.ok(ApiResponse.success(toDto(saved), "Stock restored successfully"));
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Product not found with id: " + id)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa một sản phẩm theo ID")
    public ResponseEntity<ApiResponse<Void>> deleteProduct(
            @Parameter(description = "Mã ID sản phẩm cần xóa", required = true)
            @PathVariable Long id) {

        return productRepository.findById(id)
                .map(existing -> {
                    productRepository.delete(existing);
                    return ResponseEntity.ok(ApiResponse.<Void>success(null, "Product deleted successfully"));
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error(404, "Product not found with id: " + id)));
    }

    @GetMapping("/health")
    @Operation(summary = "Product Service Health Check (Public)")
    public ResponseEntity<ApiResponse<Map<String, String>>> health() {
        return ResponseEntity.ok(ApiResponse.success(
                Map.of("status", "UP", "service", "product-service", "port", "8082"),
                "Product service is running"
        ));
    }

    private ProductDto toDto(Product product) {
        BigDecimal cost = product.getCostPrice() != null
                ? product.getCostPrice()
                : (product.getPrice() != null
                ? product.getPrice().multiply(new BigDecimal("0.70")).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);

        return ProductDto.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .price(product.getPrice())
                .costPrice(cost)
                .quantity(product.getQuantity())
                .category(product.getCategory())
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }
}
