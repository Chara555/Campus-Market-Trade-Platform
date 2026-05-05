package com.campus.market.security;

import com.campus.market.common.BizException;
import org.springframework.stereotype.Component;

@Component
public class AuthSupport {

    private final JwtUtil jwtUtil;

    public AuthSupport(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    public Long requireUserId(String authorization) {
        String token = extractToken(authorization);
        try {
            return jwtUtil.parseUserId(token);
        } catch (Exception ex) {
            throw new BizException("登录状态无效");
        }
    }

    public String requireRole(String authorization) {
        String token = extractToken(authorization);
        try {
            String role = jwtUtil.parseRole(token);
            if (role == null || role.isBlank()) {
                throw new BizException("登录状态无效");
            }
            return role;
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BizException("登录状态无效");
        }
    }

    public void requireRole(String authorization, String expectedRole) {
        String role = requireRole(authorization);
        if (!expectedRole.equals(role)) {
            throw new BizException("无权限访问");
        }
    }

    public void requireSelfOrAdmin(String authorization, Long targetUserId) {
        Long uid = requireUserId(authorization);
        String role = requireRole(authorization);
        if (!uid.equals(targetUserId) && !"ADMIN".equals(role)) {
            throw new BizException("无权限访问");
        }
    }

    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BizException("请先登录");
        }
        String token = authorization.substring("Bearer ".length()).trim();
        if (token.isEmpty()) {
            throw new BizException("请先登录");
        }
        return token;
    }
}
