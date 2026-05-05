package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@TableName("products")
public class Product {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long merchantId;
    private String storeName;
    private String name;
    private String category;
    private BigDecimal originalPrice;
    private BigDecimal discountPrice;
    private String sizeDesc;
    private String usageDesc;
    private Boolean negotiable;
    private Integer quantity;
    private String conditionLevel;
    private String status;
    private Integer salesCount;
    private BigDecimal positiveRate;
    @TableField(exist = false)
    private List<String> imageUrls;
}
