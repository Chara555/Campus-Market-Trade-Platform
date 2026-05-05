package com.campus.market.service;

import com.campus.market.dto.ProductCreateRequest;
import com.campus.market.entity.Product;
import com.campus.market.entity.ProductReview;

import java.util.List;

public interface ProductService {
    void create(ProductCreateRequest request);
    void audit(Long productId, String status);
    void offShelf(Long merchantId, Long productId);
    List<Product> search(String keyword, String sortBy);
    List<ProductReview> listReviews(Long productId);
    List<Product> listMerchantProducts(Long merchantId, String status);
    List<Product> listProductsForAdmin(String status);
}
