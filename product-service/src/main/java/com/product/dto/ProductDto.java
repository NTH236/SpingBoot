package com.product.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO đồng bộ cho sản phẩm giữa TH3 (Product), TH4 (Order), TH5 (Reporting) và TH6.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductDto {

    private Long id;
    private String name;
    private String description;

    @JsonAlias({"unit_price", "unitPrice", "price"})
    private BigDecimal price;

    @JsonAlias({"cost_price", "costPrice", "cost"})
    private BigDecimal costPrice;

    @JsonAlias({"stockQuantity", "stock_quantity", "quantity", "stock"})
    private Integer quantity;

    private String category;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @JsonProperty("stockQuantity")
    public Integer getStockQuantity() {
        return this.quantity;
    }
}
