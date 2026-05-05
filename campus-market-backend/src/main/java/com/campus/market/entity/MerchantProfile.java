package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("merchant_profiles")
public class MerchantProfile {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String businessLicenseImage;
    private String idCardImage;
    private BigDecimal satisfactionScore;
    private BigDecimal totalTurnover;
}
