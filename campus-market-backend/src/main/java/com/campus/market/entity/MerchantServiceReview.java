package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("merchant_service_reviews")
public class MerchantServiceReview {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long merchantId;
    private Long buyerId;
    private Integer rating;
    private String content;
    private LocalDateTime createdAt;
}
