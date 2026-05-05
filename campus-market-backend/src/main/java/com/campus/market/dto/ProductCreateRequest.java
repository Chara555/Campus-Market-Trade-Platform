package com.campus.market.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class ProductCreateRequest {
    @NotNull
    private Long merchantId;
    @NotBlank
    private String storeName;
    @NotBlank
    private String name;
    private String category;
    @NotNull
    private BigDecimal originalPrice;
    @NotNull
    private BigDecimal discountPrice;
    private String sizeDesc;
    private String usageDesc;
    private Boolean negotiable;
    @NotNull @Min(1)
    private Integer quantity;
    @NotBlank
    private String conditionLevel;
    private List<String> imageUrls;
}
