package com.campus.market.dto;

import lombok.Data;

@Data
public class UserUpdateRequest {
    private String realName;
    private String phone;
    private String email;
    private String city;
    private String gender;
    private String bankAccount;
    private String status;
    private Integer merchantLevel;
}
