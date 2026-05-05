package com.campus.market.controller;

import com.campus.market.common.ApiResponse;
import com.campus.market.common.BizException;
import com.campus.market.dto.CartAddRequest;
import com.campus.market.dto.CheckoutRequest;
import com.campus.market.dto.ReviewCreateRequest;
import com.campus.market.entity.CartItem;
import com.campus.market.entity.Order;
import com.campus.market.security.AuthSupport;
import com.campus.market.service.TradeService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class TradeController {

    private final TradeService tradeService;
    private final AuthSupport authSupport;

    public TradeController(TradeService tradeService, AuthSupport authSupport) {
        this.tradeService = tradeService;
        this.authSupport = authSupport;
    }

    @PostMapping("/cart/items")
    public ApiResponse<Void> addCart(@RequestHeader(value = "Authorization", required = false) String authorization,
                                     @RequestBody CartAddRequest request) {
        Long loginUserId = authSupport.requireUserId(authorization);
        if (!loginUserId.equals(request.getUserId())) throw new BizException("用户ID与登录用户不一致");
        tradeService.addCart(request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/cart/items")
    public ApiResponse<List<CartItem>> cartItems(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                 @RequestParam Long userId) {
        authSupport.requireSelfOrAdmin(authorization, userId);
        return ApiResponse.ok(tradeService.cartItems(userId));
    }

    @PostMapping("/orders/checkout")
    public ApiResponse<List<Order>> checkout(@RequestHeader(value = "Authorization", required = false) String authorization,
                                             @RequestBody CheckoutRequest request) {
        Long loginUserId = authSupport.requireUserId(authorization);
        if (!loginUserId.equals(request.getUserId())) throw new BizException("用户ID与登录用户不一致");
        return ApiResponse.ok(tradeService.checkout(request));
    }

    @PostMapping("/orders/{id}/confirm")
    public ApiResponse<Void> confirm(@RequestHeader(value = "Authorization", required = false) String authorization,
                                     @PathVariable Long id) {
        Long loginUserId = authSupport.requireUserId(authorization);
        tradeService.confirmReceive(loginUserId, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/orders/{id}/return")
    public ApiResponse<Void> returnOrder(@RequestHeader(value = "Authorization", required = false) String authorization,
                                         @PathVariable Long id) {
        Long loginUserId = authSupport.requireUserId(authorization);
        tradeService.requestReturn(loginUserId, id);
        return ApiResponse.ok(null);
    }

    @PostMapping("/merchant/orders/{id}/return-audit")
    public ApiResponse<Void> returnAudit(@RequestHeader(value = "Authorization", required = false) String authorization,
                                         @PathVariable Long id, @RequestParam boolean approved) {
        authSupport.requireRole(authorization, "MERCHANT");
        Long loginUserId = authSupport.requireUserId(authorization);
        tradeService.auditReturn(loginUserId, id, approved);
        return ApiResponse.ok(null);
    }

    @PostMapping("/orders/{id}/product-review")
    public ApiResponse<Void> productReview(@RequestHeader(value = "Authorization", required = false) String authorization,
                                           @PathVariable Long id, @RequestBody ReviewCreateRequest request) {
        Long loginUserId = authSupport.requireUserId(authorization);
        tradeService.reviewProduct(loginUserId, id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/orders/{id}/merchant-service-review")
    public ApiResponse<Void> merchantServiceReview(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                   @PathVariable Long id, @RequestBody ReviewCreateRequest request) {
        Long loginUserId = authSupport.requireUserId(authorization);
        tradeService.reviewMerchantService(loginUserId, id, request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/merchant/orders/{id}/buyer-review")
    public ApiResponse<Void> buyerReview(@RequestHeader(value = "Authorization", required = false) String authorization,
                                         @PathVariable Long id, @RequestBody ReviewCreateRequest request) {
        authSupport.requireRole(authorization, "MERCHANT");
        Long loginUserId = authSupport.requireUserId(authorization);
        tradeService.reviewBuyer(loginUserId, id, request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/orders")
    public ApiResponse<List<Order>> userOrders(@RequestHeader(value = "Authorization", required = false) String authorization,
                                               @RequestParam(required = false) String status) {
        Long loginUserId = authSupport.requireUserId(authorization);
        return ApiResponse.ok(tradeService.listUserOrders(loginUserId, status));
    }

    @GetMapping("/merchant/orders")
    public ApiResponse<List<Order>> merchantOrders(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                   @RequestParam(required = false) String status) {
        authSupport.requireRole(authorization, "MERCHANT");
        Long loginUserId = authSupport.requireUserId(authorization);
        return ApiResponse.ok(tradeService.listMerchantOrders(loginUserId, status));
    }
}
