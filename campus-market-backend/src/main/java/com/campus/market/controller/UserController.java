package com.campus.market.controller;

import com.campus.market.common.ApiResponse;
import com.campus.market.dto.AdminUserResponse;
import com.campus.market.dto.LoginRequest;
import com.campus.market.dto.LoginResponse;
import com.campus.market.dto.RegisterRequest;
import com.campus.market.dto.UserUpdateRequest;
import com.campus.market.security.AuthSupport;
import com.campus.market.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class UserController {

    private final UserService userService;
    private final AuthSupport authSupport;

    public UserController(UserService userService, AuthSupport authSupport) {
        this.userService = userService;
        this.authSupport = authSupport;
    }

    @PostMapping("/auth/register")
    public ApiResponse<Void> register(@Valid @RequestBody RegisterRequest request) {
        userService.register(request);
        return ApiResponse.ok("注册成功，等待管理员审核", null);
    }

    @PostMapping("/auth/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(userService.login(request));
    }

    @GetMapping("/admin/users")
    public ApiResponse<List<AdminUserResponse>> users(@RequestHeader(value = "Authorization", required = false) String authorization) {
        authSupport.requireRole(authorization, "ADMIN");
        return ApiResponse.ok(userService.listUsers());
    }

    @PostMapping("/admin/users/{id}/audit")
    public ApiResponse<Void> audit(@RequestHeader(value = "Authorization", required = false) String authorization,
                                   @PathVariable Long id, @RequestParam String status) {
        authSupport.requireRole(authorization, "ADMIN");
        userService.auditUser(id, status);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/admin/users/{id}")
    public ApiResponse<Void> delete(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @PathVariable Long id) {
        authSupport.requireRole(authorization, "ADMIN");
        userService.deleteUser(id);
        return ApiResponse.ok(null);
    }

    @PutMapping("/admin/users/{id}")
    public ApiResponse<Void> update(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @PathVariable Long id,
                                    @RequestBody UserUpdateRequest request) {
        authSupport.requireRole(authorization, "ADMIN");
        userService.updateUser(id, request);
        return ApiResponse.ok(null);
    }
}
