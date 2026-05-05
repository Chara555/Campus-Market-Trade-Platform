package com.campus.market.service;

import com.campus.market.dto.CartAddRequest;
import com.campus.market.dto.CheckoutRequest;
import com.campus.market.dto.ReviewCreateRequest;
import com.campus.market.entity.CartItem;
import com.campus.market.entity.Order;

import java.util.List;

public interface TradeService {
    void addCart(CartAddRequest request);
    List<CartItem> cartItems(Long userId);
    List<Order> checkout(CheckoutRequest request);
    void confirmReceive(Long buyerId, Long orderId);
    void requestReturn(Long buyerId, Long orderId);
    void auditReturn(Long merchantId, Long orderId, boolean approved);
    void reviewProduct(Long buyerId, Long orderId, ReviewCreateRequest request);
    void reviewMerchantService(Long buyerId, Long orderId, ReviewCreateRequest request);
    void reviewBuyer(Long merchantId, Long orderId, ReviewCreateRequest request);
    void autoReleaseEscrow();
    List<Order> listUserOrders(Long userId, String status);
    List<Order> listMerchantOrders(Long merchantId, String status);
}
