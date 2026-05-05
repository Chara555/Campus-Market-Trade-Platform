package com.campus.market.dto;

import lombok.Data;

@Data
public class CheckoutRequest {
    private Long userId;
    private Long merchantId;
    private Long usePoints;
}
