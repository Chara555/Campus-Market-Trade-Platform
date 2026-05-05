package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.market.common.BizException;
import com.campus.market.dto.CartAddRequest;
import com.campus.market.dto.CheckoutRequest;
import com.campus.market.dto.ReviewCreateRequest;
import com.campus.market.entity.*;
import com.campus.market.mapper.*;
import com.campus.market.service.TradeService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TradeServiceImpl implements TradeService {

    private final CartMapper cartMapper;
    private final CartItemMapper cartItemMapper;
    private final ProductMapper productMapper;
    private final WalletMapper walletMapper;
    private final PointsAccountMapper pointsAccountMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final EscrowAccountMapper escrowAccountMapper;
    private final WalletTransactionMapper walletTransactionMapper;
    private final UserMapper userMapper;
    private final ProductReviewMapper productReviewMapper;
    private final MerchantServiceReviewMapper merchantServiceReviewMapper;
    private final BuyerReviewByMerchantMapper buyerReviewByMerchantMapper;
    private final MerchantProfileMapper merchantProfileMapper;

    public TradeServiceImpl(CartMapper cartMapper, CartItemMapper cartItemMapper, ProductMapper productMapper, WalletMapper walletMapper, PointsAccountMapper pointsAccountMapper, OrderMapper orderMapper, OrderItemMapper orderItemMapper, EscrowAccountMapper escrowAccountMapper, WalletTransactionMapper walletTransactionMapper, UserMapper userMapper, ProductReviewMapper productReviewMapper, MerchantServiceReviewMapper merchantServiceReviewMapper, BuyerReviewByMerchantMapper buyerReviewByMerchantMapper, MerchantProfileMapper merchantProfileMapper) {
        this.cartMapper = cartMapper;
        this.cartItemMapper = cartItemMapper;
        this.productMapper = productMapper;
        this.walletMapper = walletMapper;
        this.pointsAccountMapper = pointsAccountMapper;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
        this.escrowAccountMapper = escrowAccountMapper;
        this.walletTransactionMapper = walletTransactionMapper;
        this.userMapper = userMapper;
        this.productReviewMapper = productReviewMapper;
        this.merchantServiceReviewMapper = merchantServiceReviewMapper;
        this.buyerReviewByMerchantMapper = buyerReviewByMerchantMapper;
        this.merchantProfileMapper = merchantProfileMapper;
    }

    @Override
    public void addCart(CartAddRequest request) {
        if (request.getUserId() == null || request.getProductId() == null || request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new BizException("购物车参数不完整");
        }
        Product product = productMapper.selectById(request.getProductId());
        if (product == null || !"ON_SHELF".equals(product.getStatus())) throw new BizException("商品不可购买");

        Cart cart = cartMapper.selectOne(new LambdaQueryWrapper<Cart>().eq(Cart::getUserId, request.getUserId()));
        if (cart == null) {
            cart = new Cart();
            cart.setUserId(request.getUserId());
            cartMapper.insert(cart);
        }
        CartItem exists = cartItemMapper.selectOne(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getCartId, cart.getId())
                .eq(CartItem::getProductId, request.getProductId()));
        if (exists != null) {
            exists.setQuantity(exists.getQuantity() + request.getQuantity());
            cartItemMapper.updateById(exists);
            return;
        }
        CartItem item = new CartItem();
        item.setCartId(cart.getId());
        item.setProductId(request.getProductId());
        item.setQuantity(request.getQuantity());
        cartItemMapper.insert(item);
    }

    @Override
    public List<CartItem> cartItems(Long userId) {
        Cart cart = cartMapper.selectOne(new LambdaQueryWrapper<Cart>().eq(Cart::getUserId, userId));
        if (cart == null) return List.of();
        return cartItemMapper.selectList(new LambdaQueryWrapper<CartItem>().eq(CartItem::getCartId, cart.getId()));
    }

    @Override
    @Transactional
    public List<Order> checkout(CheckoutRequest request) {
        if (request.getUserId() == null) throw new BizException("用户ID不能为空");
        List<CartItem> items = cartItems(request.getUserId());
        if (items.isEmpty()) throw new BizException("购物车为空");

        Map<Long, List<CartItem>> byMerchant = new LinkedHashMap<>();
        Map<Long, Product> productMap = new HashMap<>();
        BigDecimal grandTotal = BigDecimal.ZERO;
        for (CartItem item : items) {
            Product product = productMapper.selectById(item.getProductId());
            if (product == null || !"ON_SHELF".equals(product.getStatus())) throw new BizException("购物车存在不可购买商品");
            if (product.getQuantity() < item.getQuantity()) throw new BizException("库存不足");
            productMap.put(product.getId(), product);
            byMerchant.computeIfAbsent(product.getMerchantId(), k -> new ArrayList<>()).add(item);
            grandTotal = grandTotal.add(product.getDiscountPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }

        Wallet buyerWallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>().eq(Wallet::getUserId, request.getUserId()));
        if (buyerWallet == null) throw new BizException("钱包不存在");

        BigDecimal pointsDeduct = BigDecimal.ZERO;
        PointsAccount points = pointsAccountMapper.selectOne(new LambdaQueryWrapper<PointsAccount>().eq(PointsAccount::getUserId, request.getUserId()));
        if (request.getUsePoints() != null && request.getUsePoints() > 0) {
            long canUse = Math.min(points == null ? 0 : points.getPoints(), request.getUsePoints());
            pointsDeduct = BigDecimal.valueOf(canUse).divide(BigDecimal.valueOf(100), 2, RoundingMode.DOWN);
            if (points != null) {
                points.setPoints(points.getPoints() - canUse);
                pointsAccountMapper.updateById(points);
            }
        }

        BigDecimal needPay = grandTotal.subtract(pointsDeduct);
        if (needPay.compareTo(BigDecimal.ZERO) < 0) needPay = BigDecimal.ZERO;
        if (buyerWallet.getBalance().compareTo(needPay) < 0) throw new BizException("余额不足");
        buyerWallet.setBalance(buyerWallet.getBalance().subtract(needPay));
        walletMapper.updateById(buyerWallet);
        if (needPay.compareTo(BigDecimal.ZERO) > 0) {
            addWalletTransaction(request.getUserId(), "PURCHASE", "EXPENSE", needPay, "购物消费", null);
        }

        List<Order> created = new ArrayList<>();
        BigDecimal allocated = BigDecimal.ZERO;
        int merchantCount = byMerchant.size();
        int idx = 0;
        for (Map.Entry<Long, List<CartItem>> e : byMerchant.entrySet()) {
            idx++;
            Long merchantId = e.getKey();
            List<CartItem> merchantItems = e.getValue();
            BigDecimal merchantTotal = merchantItems.stream()
                    .map(ci -> productMap.get(ci.getProductId()).getDiscountPrice().multiply(BigDecimal.valueOf(ci.getQuantity())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal share;
            if (idx == merchantCount) {
                share = needPay.subtract(allocated);
            } else if (grandTotal.compareTo(BigDecimal.ZERO) == 0) {
                share = BigDecimal.ZERO;
            } else {
                share = needPay.multiply(merchantTotal).divide(grandTotal, 2, RoundingMode.HALF_UP);
            }
            allocated = allocated.add(share);

            Order order = new Order();
            order.setBuyerId(request.getUserId());
            order.setMerchantId(merchantId);
            order.setTotalAmount(merchantTotal);
            order.setPointsDeductAmount(merchantTotal.subtract(share));
            order.setStatus("ORDERED");
            orderMapper.insert(order);
            created.add(order);

            BigDecimal feeRate = feeRateByMerchantLevel(merchantId);
            BigDecimal feeAmount = share.multiply(feeRate).setScale(2, RoundingMode.HALF_UP);
            EscrowAccount escrow = new EscrowAccount();
            escrow.setOrderId(order.getId());
            escrow.setMerchantId(merchantId);
            escrow.setEscrowAmount(share);
            escrow.setFeeAmount(feeAmount);
            escrow.setReleaseStatus("HOLDING");
            escrow.setReleaseAt(LocalDateTime.now().plusDays(7));
            escrowAccountMapper.insert(escrow);

            for (CartItem item : merchantItems) {
                Product p = productMap.get(item.getProductId());
                p.setQuantity(p.getQuantity() - item.getQuantity());
                p.setSalesCount(p.getSalesCount() + item.getQuantity());
                if (p.getQuantity() == 0) p.setStatus("SOLD_OUT");
                productMapper.updateById(p);

                OrderItem oi = new OrderItem();
                oi.setOrderId(order.getId());
                oi.setProductId(p.getId());
                oi.setQuantity(item.getQuantity());
                oi.setPrice(p.getDiscountPrice());
                orderItemMapper.insert(oi);
            }
        }

        if (points == null) {
            points = new PointsAccount();
            points.setUserId(request.getUserId());
            points.setPoints(grandTotal.longValue());
            pointsAccountMapper.insert(points);
        } else {
            points.setPoints(points.getPoints() + grandTotal.longValue());
            pointsAccountMapper.updateById(points);
        }

        Cart cart = cartMapper.selectOne(new LambdaQueryWrapper<Cart>().eq(Cart::getUserId, request.getUserId()));
        if (cart != null) {
            cartItemMapper.delete(new LambdaQueryWrapper<CartItem>().eq(CartItem::getCartId, cart.getId()));
        }
        return created;
    }

    @Override
    @Transactional
    public void confirmReceive(Long buyerId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) throw new BizException("订单不存在");
        if (!buyerId.equals(order.getBuyerId())) throw new BizException("无权操作该订单");
        if (!"ORDERED".equals(order.getStatus())) throw new BizException("订单状态不允许确认收货");
        order.setStatus("RECEIVED");
        order.setConfirmedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        releaseEscrowIfHolding(orderId);
    }

    @Override
    public void requestReturn(Long buyerId, Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) throw new BizException("订单不存在");
        if (!buyerId.equals(order.getBuyerId())) throw new BizException("无权操作该订单");
        if (order.getConfirmedAt() == null) throw new BizException("未收货不能退货");
        if (order.getConfirmedAt().plusHours(24).isBefore(LocalDateTime.now())) throw new BizException("超过24小时退货时限");
        order.setStatus("RETURN_REQUESTED");
        order.setReturnRequestedAt(LocalDateTime.now());
        orderMapper.updateById(order);
    }

    @Override
    @Transactional
    public void auditReturn(Long merchantId, Long orderId, boolean approved) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) throw new BizException("订单不存在");
        if (!merchantId.equals(order.getMerchantId())) throw new BizException("无权审核该订单");
        if (!"RETURN_REQUESTED".equals(order.getStatus())) throw new BizException("当前订单不可退货审核");
        if (!approved) {
            order.setStatus("RETURN_REJECTED");
            orderMapper.updateById(order);
            return;
        }

        EscrowAccount escrow = escrowAccountMapper.selectOne(new LambdaQueryWrapper<EscrowAccount>().eq(EscrowAccount::getOrderId, orderId));
        if (escrow == null) throw new BizException("托管账户不存在");

        Wallet buyerWallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>().eq(Wallet::getUserId, order.getBuyerId()));
        if (buyerWallet == null) {
            buyerWallet = new Wallet();
            buyerWallet.setUserId(order.getBuyerId());
            buyerWallet.setBalance(BigDecimal.ZERO);
            buyerWallet.setFrozenBalance(BigDecimal.ZERO);
            walletMapper.insert(buyerWallet);
        }

        if ("HOLDING".equals(escrow.getReleaseStatus())) {
            buyerWallet.setBalance(buyerWallet.getBalance().add(escrow.getEscrowAmount()));
            walletMapper.updateById(buyerWallet);
            addWalletTransaction(order.getBuyerId(), "REFUND", "INCOME", escrow.getEscrowAmount(), "退货退款", orderId);
            escrow.setReleaseStatus("REFUNDED");
            escrowAccountMapper.updateById(escrow);
        } else if ("RELEASED".equals(escrow.getReleaseStatus())) {
            Wallet merchantWallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>().eq(Wallet::getUserId, merchantId));
            if (merchantWallet == null || merchantWallet.getBalance().compareTo(escrow.getEscrowAmount().subtract(escrow.getFeeAmount())) < 0) {
                throw new BizException("商家余额不足，无法退款");
            }
            merchantWallet.setBalance(merchantWallet.getBalance().subtract(escrow.getEscrowAmount().subtract(escrow.getFeeAmount())));
            walletMapper.updateById(merchantWallet);
            buyerWallet.setBalance(buyerWallet.getBalance().add(escrow.getEscrowAmount()));
            walletMapper.updateById(buyerWallet);
            addWalletTransaction(order.getBuyerId(), "REFUND", "INCOME", escrow.getEscrowAmount(), "退货退款", orderId);
            escrow.setReleaseStatus("RELEASED_REFUNDED");
            escrowAccountMapper.updateById(escrow);
        }
        order.setStatus("RETURN_APPROVED");
        orderMapper.updateById(order);
    }

    @Override
    public void reviewProduct(Long buyerId, Long orderId, ReviewCreateRequest request) {
        requireReceivedOrderByBuyer(orderId, buyerId);
        if (request.getProductId() == null) throw new BizException("请提供商品ID");
        OrderItem orderItem = orderItemMapper.selectOne(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId)
                .eq(OrderItem::getProductId, request.getProductId()));
        if (orderItem == null) throw new BizException("该订单不包含此商品");
        ProductReview review = new ProductReview();
        review.setOrderId(orderId);
        review.setBuyerId(buyerId);
        review.setProductId(request.getProductId());
        review.setRating(request.getRating());
        review.setContent(request.getContent());
        productReviewMapper.insert(review);
        recomputeProductRate(request.getProductId());
    }

    @Override
    public void reviewMerchantService(Long buyerId, Long orderId, ReviewCreateRequest request) {
        Order order = requireReceivedOrderByBuyer(orderId, buyerId);
        MerchantServiceReview review = new MerchantServiceReview();
        review.setOrderId(orderId);
        review.setBuyerId(buyerId);
        review.setMerchantId(order.getMerchantId());
        review.setRating(request.getRating());
        review.setContent(request.getContent());
        merchantServiceReviewMapper.insert(review);
        updateMerchantSatisfaction(order.getMerchantId());
    }

    @Override
    public void reviewBuyer(Long merchantId, Long orderId, ReviewCreateRequest request) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) throw new BizException("订单不存在");
        if (!merchantId.equals(order.getMerchantId())) throw new BizException("无权评价该买家");
        if (!"RECEIVED".equals(order.getStatus()) && !"AUTO_RECEIVED".equals(order.getStatus())) throw new BizException("订单未完成，不能评价买家");
        BuyerReviewByMerchant review = new BuyerReviewByMerchant();
        review.setOrderId(orderId);
        review.setMerchantId(merchantId);
        review.setBuyerId(order.getBuyerId());
        review.setRating(request.getRating());
        review.setContent(request.getContent());
        buyerReviewByMerchantMapper.insert(review);
        recomputeBuyerRate(order.getBuyerId());
    }

    @Override
    @Scheduled(cron = "0 */1 * * * ?")
    public void autoReleaseEscrow() {
        List<EscrowAccount> due = escrowAccountMapper.selectList(new LambdaQueryWrapper<EscrowAccount>()
                .eq(EscrowAccount::getReleaseStatus, "HOLDING")
                .le(EscrowAccount::getReleaseAt, LocalDateTime.now()));
        for (EscrowAccount escrow : due) {
            Order order = orderMapper.selectById(escrow.getOrderId());
            if (order == null || !"ORDERED".equals(order.getStatus())) continue;
            order.setStatus("AUTO_RECEIVED");
            order.setConfirmedAt(LocalDateTime.now());
            orderMapper.updateById(order);
            releaseEscrowIfHolding(order.getId());
        }
    }

    @Override
    public List<Order> listUserOrders(Long userId, String status) {
        LambdaQueryWrapper<Order> qw = new LambdaQueryWrapper<Order>().eq(Order::getBuyerId, userId);
        if (status != null && !status.isBlank()) qw.eq(Order::getStatus, status);
        return orderMapper.selectList(qw);
    }

    @Override
    public List<Order> listMerchantOrders(Long merchantId, String status) {
        LambdaQueryWrapper<Order> qw = new LambdaQueryWrapper<Order>().eq(Order::getMerchantId, merchantId);
        if (status != null && !status.isBlank()) qw.eq(Order::getStatus, status);
        return orderMapper.selectList(qw);
    }

    @Scheduled(cron = "0 */5 * * * ?")
    public void adjustMerchantLevel() {
        List<User> merchants = userMapper.selectList(new LambdaQueryWrapper<User>().eq(User::getRole, "MERCHANT"));
        for (User merchant : merchants) {
            MerchantProfile profile = merchantProfileMapper.selectOne(new LambdaQueryWrapper<MerchantProfile>().eq(MerchantProfile::getUserId, merchant.getId()));
            if (profile == null) continue;
            BigDecimal turnover = profile.getTotalTurnover() == null ? BigDecimal.ZERO : profile.getTotalTurnover();
            BigDecimal score = profile.getSatisfactionScore() == null ? new BigDecimal("100") : profile.getSatisfactionScore();
            int level = computeLevel(turnover, score);
            if (merchant.getMerchantLevel() == null || merchant.getMerchantLevel() != level) {
                merchant.setMerchantLevel(level);
                userMapper.updateById(merchant);
            }
        }
    }

    private int computeLevel(BigDecimal turnover, BigDecimal score) {
        if (turnover.compareTo(new BigDecimal("50000")) >= 0 && score.compareTo(new BigDecimal("95")) >= 0) return 1;
        if (turnover.compareTo(new BigDecimal("20000")) >= 0 && score.compareTo(new BigDecimal("90")) >= 0) return 2;
        if (turnover.compareTo(new BigDecimal("10000")) >= 0 && score.compareTo(new BigDecimal("85")) >= 0) return 3;
        if (turnover.compareTo(new BigDecimal("5000")) >= 0 && score.compareTo(new BigDecimal("80")) >= 0) return 4;
        return 5;
    }

    private void addWalletTransaction(Long userId, String type, String nature, BigDecimal amount, String description, Long relatedOrderId) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) return;
        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setType(type);
        tx.setNature(nature);
        tx.setAmount(amount);
        tx.setDescription(description);
        tx.setRelatedOrderId(relatedOrderId);
        tx.setCreatedAt(LocalDateTime.now());
        walletTransactionMapper.insert(tx);
    }

    private void releaseEscrowIfHolding(Long orderId) {
        EscrowAccount escrow = escrowAccountMapper.selectOne(new LambdaQueryWrapper<EscrowAccount>()
                .eq(EscrowAccount::getOrderId, orderId)
                .eq(EscrowAccount::getReleaseStatus, "HOLDING"));
        if (escrow == null) return;

        BigDecimal merchantIncome = escrow.getEscrowAmount().subtract(escrow.getFeeAmount());
        if (merchantIncome.compareTo(BigDecimal.ZERO) < 0) merchantIncome = BigDecimal.ZERO;
        Wallet merchantWallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>().eq(Wallet::getUserId, escrow.getMerchantId()));
        if (merchantWallet == null) {
            merchantWallet = new Wallet();
            merchantWallet.setUserId(escrow.getMerchantId());
            merchantWallet.setBalance(merchantIncome);
            merchantWallet.setFrozenBalance(BigDecimal.ZERO);
            walletMapper.insert(merchantWallet);
        } else {
            merchantWallet.setBalance(merchantWallet.getBalance().add(merchantIncome));
            walletMapper.updateById(merchantWallet);
        }
        escrow.setReleaseStatus("RELEASED");
        escrowAccountMapper.updateById(escrow);

        addWalletTransaction(escrow.getMerchantId(), "SETTLEMENT", "INCOME", merchantIncome, "订单结算", orderId);

        MerchantProfile profile = merchantProfileMapper.selectOne(new LambdaQueryWrapper<MerchantProfile>().eq(MerchantProfile::getUserId, escrow.getMerchantId()));
        if (profile != null) {
            BigDecimal old = profile.getTotalTurnover() == null ? BigDecimal.ZERO : profile.getTotalTurnover();
            profile.setTotalTurnover(old.add(merchantIncome));
            merchantProfileMapper.updateById(profile);
        }
    }

    private BigDecimal feeRateByMerchantLevel(Long merchantId) {
        User merchant = userMapper.selectById(merchantId);
        if (merchant == null || merchant.getMerchantLevel() == null) return BigDecimal.ZERO;
        return switch (merchant.getMerchantLevel()) {
            case 1 -> new BigDecimal("0.001");
            case 2 -> new BigDecimal("0.002");
            case 3 -> new BigDecimal("0.005");
            case 4 -> new BigDecimal("0.0075");
            case 5 -> new BigDecimal("0.01");
            default -> BigDecimal.ZERO;
        };
    }

    private Order requireReceivedOrderByBuyer(Long orderId, Long buyerId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) throw new BizException("订单不存在");
        if (!buyerId.equals(order.getBuyerId())) throw new BizException("无权评价该订单");
        if (!"RECEIVED".equals(order.getStatus()) && !"AUTO_RECEIVED".equals(order.getStatus())) throw new BizException("订单未完成，不能评价");
        return order;
    }

    private void recomputeProductRate(Long productId) {
        List<ProductReview> reviews = productReviewMapper.selectList(new LambdaQueryWrapper<ProductReview>().eq(ProductReview::getProductId, productId));
        if (reviews.isEmpty()) return;
        double avg = reviews.stream().mapToInt(ProductReview::getRating).average().orElse(5);
        Product product = productMapper.selectById(productId);
        if (product != null) {
            product.setPositiveRate(BigDecimal.valueOf(avg * 20).setScale(2, RoundingMode.HALF_UP));
            productMapper.updateById(product);
        }
    }

    private void recomputeBuyerRate(Long buyerId) {
        List<BuyerReviewByMerchant> reviews = buyerReviewByMerchantMapper.selectList(new LambdaQueryWrapper<BuyerReviewByMerchant>().eq(BuyerReviewByMerchant::getBuyerId, buyerId));
        if (reviews.isEmpty()) return;
        double avg = reviews.stream().mapToInt(BuyerReviewByMerchant::getRating).average().orElse(5);
        User buyer = userMapper.selectById(buyerId);
        if (buyer != null) {
            buyer.setBuyerPositiveRate(avg * 20);
            userMapper.updateById(buyer);
        }
    }

    private void updateMerchantSatisfaction(Long merchantId) {
        List<MerchantServiceReview> reviews = merchantServiceReviewMapper.selectList(new LambdaQueryWrapper<MerchantServiceReview>().eq(MerchantServiceReview::getMerchantId, merchantId));
        if (reviews.isEmpty()) return;
        BigDecimal score = BigDecimal.valueOf(reviews.stream().collect(Collectors.averagingInt(MerchantServiceReview::getRating)) * 20.0)
                .setScale(2, RoundingMode.HALF_UP);
        MerchantProfile profile = merchantProfileMapper.selectOne(new LambdaQueryWrapper<MerchantProfile>().eq(MerchantProfile::getUserId, merchantId));
        if (profile != null) {
            profile.setSatisfactionScore(score);
            merchantProfileMapper.updateById(profile);
        }
    }
}
