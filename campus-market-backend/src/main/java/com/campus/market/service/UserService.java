package com.campus.market.service;

import com.campus.market.dto.AdminUserResponse;
import com.campus.market.dto.LoginRequest;
import com.campus.market.dto.LoginResponse;
import com.campus.market.dto.RegisterRequest;
import com.campus.market.dto.UserUpdateRequest;

import java.util.List;

public interface UserService {
    void register(RegisterRequest request);
    LoginResponse login(LoginRequest request);
    List<AdminUserResponse> listUsers();
    void auditUser(Long userId, String status);
    void updateUser(Long userId, UserUpdateRequest request);
    void deleteUser(Long userId);
}
