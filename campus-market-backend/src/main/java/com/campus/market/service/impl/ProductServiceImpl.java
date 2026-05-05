package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.market.common.BizException;
import com.campus.market.dto.ProductCreateRequest;
import com.campus.market.entity.Product;
import com.campus.market.entity.ProductImage;
import com.campus.market.entity.ProductReview;
import com.campus.market.mapper.ProductImageMapper;
import com.campus.market.mapper.ProductMapper;
import com.campus.market.mapper.ProductReviewMapper;
import com.campus.market.service.ProductService;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductMapper productMapper;
    private final ProductImageMapper productImageMapper;
    private final ProductReviewMapper productReviewMapper;

    public ProductServiceImpl(ProductMapper productMapper, ProductImageMapper productImageMapper, ProductReviewMapper productReviewMapper) {
        this.productMapper = productMapper;
        this.productImageMapper = productImageMapper;
        this.productReviewMapper = productReviewMapper;
    }

    @Override
    public void create(ProductCreateRequest request) {
        Product product = new Product();
        product.setMerchantId(request.getMerchantId());
        product.setStoreName(request.getStoreName());
        product.setName(request.getName());
        product.setCategory(request.getCategory());
        product.setOriginalPrice(request.getOriginalPrice());
        product.setDiscountPrice(request.getDiscountPrice());
        product.setSizeDesc(request.getSizeDesc());
        product.setUsageDesc(request.getUsageDesc());
        product.setNegotiable(Boolean.TRUE.equals(request.getNegotiable()));
        product.setQuantity(request.getQuantity());
        product.setConditionLevel(request.getConditionLevel());
        product.setStatus("PENDING_REVIEW");
        product.setSalesCount(0);
        product.setPositiveRate(java.math.BigDecimal.valueOf(100));
        productMapper.insert(product);

        if (request.getImageUrls() != null) {
            for (String imageUrl : request.getImageUrls()) {
                if (imageUrl == null || imageUrl.isBlank()) continue;
                ProductImage img = new ProductImage();
                img.setProductId(product.getId());
                img.setImageUrl(imageUrl);
                productImageMapper.insert(img);
            }
        }
    }

    @Override
    public void audit(Long productId, String status) {
        Product product = productMapper.selectById(productId);
        if (product == null) throw new BizException("商品不存在");
        if (!"ON_SHELF".equals(status) && !"REJECTED".equals(status)) throw new BizException("状态非法");
        product.setStatus(status);
        productMapper.updateById(product);
    }

    @Override
    public void offShelf(Long merchantId, Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null) throw new BizException("商品不存在");
        if (!merchantId.equals(product.getMerchantId())) throw new BizException("无权下架他人商品");
        product.setStatus("OFF_SHELF");
        productMapper.updateById(product);
    }

    @Override
    public List<Product> search(String keyword, String sortBy) {
        List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .like(keyword != null && !keyword.isBlank(), Product::getName, keyword)
                .eq(Product::getStatus, "ON_SHELF"));
        for (Product p : products) {
            List<ProductImage> images = productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>().eq(ProductImage::getProductId, p.getId()));
            p.setImageUrls(images.stream().map(ProductImage::getImageUrl).toList());
        }
        if ("price".equals(sortBy)) {
            return products.stream().sorted(Comparator.comparing(Product::getDiscountPrice)).toList();
        }
        if ("sales".equals(sortBy)) {
            return products.stream().sorted(Comparator.comparing(Product::getSalesCount).reversed()).toList();
        }
        if ("rate".equals(sortBy)) {
            return products.stream().sorted(Comparator.comparing(Product::getPositiveRate).reversed()).toList();
        }
        return products;
    }

    @Override
    public List<ProductReview> listReviews(Long productId) {
        return productReviewMapper.selectList(new LambdaQueryWrapper<ProductReview>().eq(ProductReview::getProductId, productId));
    }

    @Override
    public List<Product> listMerchantProducts(Long merchantId, String status) {
        LambdaQueryWrapper<Product> qw = new LambdaQueryWrapper<Product>().eq(Product::getMerchantId, merchantId);
        if (status != null && !status.isBlank()) qw.eq(Product::getStatus, status);
        List<Product> products = productMapper.selectList(qw);
        for (Product p : products) {
            List<ProductImage> images = productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>().eq(ProductImage::getProductId, p.getId()));
            p.setImageUrls(images.stream().map(ProductImage::getImageUrl).toList());
        }
        return products;
    }

    @Override
    public List<Product> listProductsForAdmin(String status) {
        LambdaQueryWrapper<Product> qw = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            qw.eq(Product::getStatus, status);
        }
        List<Product> products = productMapper.selectList(qw);
        for (Product p : products) {
            List<ProductImage> images = productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>().eq(ProductImage::getProductId, p.getId()));
            p.setImageUrls(images.stream().map(ProductImage::getImageUrl).toList());
        }
        return products;
    }
}
