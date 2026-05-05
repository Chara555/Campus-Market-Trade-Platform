package com.campus.market.dto;

import com.campus.market.entity.User;
import lombok.Data;

@Data
public class AdminUserResponse {
    private Long id;
    private String username;
    private String realName;
    private String phone;
    private String email;
    private String city;
    private String gender;
    private String bankAccount;
    private String role;
    private String status;
    private Integer merchantLevel;
    private Double buyerPositiveRate;
    private String businessLicenseImage;
    private String idCardImage;

    public static AdminUserResponse from(User user) {
        AdminUserResponse response = new AdminUserResponse();
        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setRealName(user.getRealName());
        response.setPhone(user.getPhone());
        response.setEmail(user.getEmail());
        response.setCity(user.getCity());
        response.setGender(user.getGender());
        response.setBankAccount(user.getBankAccount());
        response.setRole(user.getRole());
        response.setStatus(user.getStatus());
        response.setMerchantLevel(user.getMerchantLevel());
        response.setBuyerPositiveRate(user.getBuyerPositiveRate());
        return response;
    }
}
