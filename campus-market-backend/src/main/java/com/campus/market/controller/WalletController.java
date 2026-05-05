package com.campus.market.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.market.common.ApiResponse;
import com.campus.market.common.BizException;
import com.campus.market.entity.PointsAccount;
import com.campus.market.entity.Wallet;
import com.campus.market.entity.WalletTransaction;
import com.campus.market.mapper.PointsAccountMapper;
import com.campus.market.mapper.WalletMapper;
import com.campus.market.mapper.WalletTransactionMapper;
import com.campus.market.security.AuthSupport;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api")
public class WalletController {

    private final WalletMapper walletMapper;
    private final PointsAccountMapper pointsAccountMapper;
    private final WalletTransactionMapper walletTransactionMapper;
    private final AuthSupport authSupport;

    public WalletController(WalletMapper walletMapper, PointsAccountMapper pointsAccountMapper, WalletTransactionMapper walletTransactionMapper, AuthSupport authSupport) {
        this.walletMapper = walletMapper;
        this.pointsAccountMapper = pointsAccountMapper;
        this.walletTransactionMapper = walletTransactionMapper;
        this.authSupport = authSupport;
    }

    @PostMapping("/admin/wallet/recharge")
    public ApiResponse<Void> recharge(@RequestHeader(value = "Authorization", required = false) String authorization,
                                      @RequestParam Long userId, @RequestParam BigDecimal amount) {
        authSupport.requireRole(authorization, "ADMIN");
        Wallet wallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>().eq(Wallet::getUserId, userId));
        if (wallet == null) {
            wallet = new Wallet();
            wallet.setUserId(userId);
            wallet.setBalance(amount);
            wallet.setFrozenBalance(BigDecimal.ZERO);
            walletMapper.insert(wallet);
        } else {
            wallet.setBalance(wallet.getBalance().add(amount));
            walletMapper.updateById(wallet);
        }

        PointsAccount points = pointsAccountMapper.selectOne(new LambdaQueryWrapper<PointsAccount>().eq(PointsAccount::getUserId, userId));
        if (points == null) {
            points = new PointsAccount();
            points.setUserId(userId);
            points.setPoints(0L);
            pointsAccountMapper.insert(points);
        }

        WalletTransaction tx = new WalletTransaction();
        tx.setUserId(userId);
        tx.setType("RECHARGE");
        tx.setNature("INCOME");
        tx.setAmount(amount);
        tx.setDescription("管理员充值");
        tx.setCreatedAt(LocalDateTime.now());
        walletTransactionMapper.insert(tx);

        return ApiResponse.ok(null);
    }

    @GetMapping("/wallet")
    public ApiResponse<Wallet> wallet(@RequestHeader(value = "Authorization", required = false) String authorization,
                                      @RequestParam Long userId) {
        authSupport.requireSelfOrAdmin(authorization, userId);
        Wallet wallet = walletMapper.selectOne(new LambdaQueryWrapper<Wallet>().eq(Wallet::getUserId, userId));
        if (wallet == null) throw new BizException("钱包不存在");
        return ApiResponse.ok(wallet);
    }

    @GetMapping("/points")
    public ApiResponse<PointsAccount> points(@RequestHeader(value = "Authorization", required = false) String authorization,
                                             @RequestParam Long userId) {
        authSupport.requireSelfOrAdmin(authorization, userId);
        PointsAccount points = pointsAccountMapper.selectOne(new LambdaQueryWrapper<PointsAccount>().eq(PointsAccount::getUserId, userId));
        if (points == null) {
            points = new PointsAccount();
            points.setUserId(userId);
            points.setPoints(0L);
            pointsAccountMapper.insert(points);
        }
        return ApiResponse.ok(points);
    }

    @GetMapping("/wallet/transactions")
    public ApiResponse<List<WalletTransaction>> transactions(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                             @RequestParam Long userId) {
        authSupport.requireSelfOrAdmin(authorization, userId);
        List<WalletTransaction> list = walletTransactionMapper.selectList(
                new LambdaQueryWrapper<WalletTransaction>()
                        .eq(WalletTransaction::getUserId, userId)
                        .orderByDesc(WalletTransaction::getCreatedAt)
                        .orderByDesc(WalletTransaction::getId)
        );
        return ApiResponse.ok(list);
    }
}
