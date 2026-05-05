package com.campus.market.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank(message = "用户名不能为空")
    private String username;
    @NotBlank(message = "密码不能为空")
    private String password;
    @NotBlank(message = "真实姓名不能为空")
    private String realName;
    @NotBlank(message = "手机号不能为空")
    private String phone;
    private String email;
    private String city;
    private String gender;
    @Pattern(regexp = "^$|\\d{16}", message = "银行卡必须16位数字")
    private String bankAccount;
    @NotBlank(message = "角色不能为空")
    private String role;
    private String businessLicenseImage;
    private String idCardImage;
    @NotBlank(message = "验证码ID不能为空")
    private String captchaId;
    @NotBlank(message = "验证码不能为空")
    private String captchaCode;
}
