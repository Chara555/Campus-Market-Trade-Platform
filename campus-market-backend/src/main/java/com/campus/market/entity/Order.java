package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("orders")
public class Order {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long buyerId;
    private Long merchantId;
    private BigDecimal totalAmount;
    private BigDecimal pointsDeductAmount;
    private String status;
    private LocalDateTime orderedAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime returnRequestedAt;
}
