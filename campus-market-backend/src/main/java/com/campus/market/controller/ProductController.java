package com.campus.market.controller;

import com.campus.market.common.ApiResponse;
import com.campus.market.common.BizException;
import com.campus.market.dto.ProductCreateRequest;
import com.campus.market.entity.Product;
import com.campus.market.entity.ProductReview;
import com.campus.market.security.AuthSupport;
import com.campus.market.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ProductController {

    private final ProductService productService;
    private final AuthSupport authSupport;

    public ProductController(ProductService productService, AuthSupport authSupport) {
        this.productService = productService;
        this.authSupport = authSupport;
    }

    @PostMapping("/merchant/products")
    public ApiResponse<Void> create(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @Valid @RequestBody ProductCreateRequest request) {
        authSupport.requireRole(authorization, "MERCHANT");
        Long loginUserId = authSupport.requireUserId(authorization);
        if (!loginUserId.equals(request.getMerchantId())) {
            throw new BizException("商家ID与登录用户不一致");
        }
        productService.create(request);
        return ApiResponse.ok(null);
    }

    @PostMapping("/admin/products/{id}/audit")
    public ApiResponse<Void> audit(@RequestHeader(value = "Authorization", required = false) String authorization,
                                   @PathVariable Long id, @RequestParam String status) {
        authSupport.requireRole(authorization, "ADMIN");
        productService.audit(id, status);
        return ApiResponse.ok(null);
    }

    @GetMapping("/admin/products")
    public ApiResponse<List<Product>> adminProducts(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                    @RequestParam(required = false) String status) {
        authSupport.requireRole(authorization, "ADMIN");
        return ApiResponse.ok(productService.listProductsForAdmin(status));
    }

    @PostMapping("/merchant/products/{id}/off-shelf")
    public ApiResponse<Void> offShelf(@RequestHeader(value = "Authorization", required = false) String authorization,
                                      @PathVariable Long id) {
        authSupport.requireRole(authorization, "MERCHANT");
        Long loginUserId = authSupport.requireUserId(authorization);
        productService.offShelf(loginUserId, id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/products")
    public ApiResponse<List<Product>> search(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String sortBy) {
        return ApiResponse.ok(productService.search(keyword, sortBy));
    }

    @GetMapping("/products/{id}/reviews")
    public ApiResponse<List<ProductReview>> reviews(@PathVariable Long id) {
        return ApiResponse.ok(productService.listReviews(id));
    }

    @GetMapping("/merchant/products")
    public ApiResponse<List<Product>> merchantProducts(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                       @RequestParam(required = false) String status) {
        authSupport.requireRole(authorization, "MERCHANT");
        Long merchantId = authSupport.requireUserId(authorization);
        return ApiResponse.ok(productService.listMerchantProducts(merchantId, status));
    }
}
