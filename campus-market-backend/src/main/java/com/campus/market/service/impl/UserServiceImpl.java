package com.campus.market.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.market.common.BizException;
import com.campus.market.dto.AdminUserResponse;
import com.campus.market.dto.LoginRequest;
import com.campus.market.dto.LoginResponse;
import com.campus.market.dto.RegisterRequest;
import com.campus.market.dto.UserUpdateRequest;
import com.campus.market.entity.MerchantProfile;
import com.campus.market.entity.User;
import com.campus.market.mapper.MerchantProfileMapper;
import com.campus.market.mapper.UserMapper;
import com.campus.market.security.JwtUtil;
import com.campus.market.service.CaptchaService;
import com.campus.market.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final MerchantProfileMapper merchantProfileMapper;
    private final CaptchaService captchaService;

    public UserServiceImpl(UserMapper userMapper, PasswordEncoder passwordEncoder, JwtUtil jwtUtil,
                           MerchantProfileMapper merchantProfileMapper, CaptchaService captchaService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.merchantProfileMapper = merchantProfileMapper;
        this.captchaService = captchaService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void register(RegisterRequest request) {
        captchaService.verify(request.getCaptchaId(), request.getCaptchaCode());

        User exists = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername()));
        if (exists != null) throw new BizException("用户名已存在");
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            User phoneExists = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getPhone, request.getPhone()));
            if (phoneExists != null) throw new BizException("该手机号已被注册");
        }
        if (!"USER".equals(request.getRole()) && !"MERCHANT".equals(request.getRole())) throw new BizException("角色非法");

        if ("MERCHANT".equals(request.getRole())) {
            if (request.getBusinessLicenseImage() == null || request.getBusinessLicenseImage().isBlank()) {
                throw new BizException("商家注册必须上传营业执照");
            }
            if (request.getIdCardImage() == null || request.getIdCardImage().isBlank()) {
                throw new BizException("商家注册必须上传身份证");
            }
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        user.setCity(request.getCity());
        user.setGender(request.getGender());
        user.setBankAccount(request.getBankAccount());
        user.setRole(request.getRole());
        user.setStatus("MERCHANT".equals(request.getRole()) ? "PENDING" : "APPROVED");
        user.setMerchantLevel("MERCHANT".equals(request.getRole()) ? 1 : null);
        userMapper.insert(user);

        if ("MERCHANT".equals(request.getRole())) {
            MerchantProfile profile = new MerchantProfile();
            profile.setUserId(user.getId());
            profile.setBusinessLicenseImage(request.getBusinessLicenseImage());
            profile.setIdCardImage(request.getIdCardImage());
            merchantProfileMapper.insert(profile);
        }
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, request.getUsername()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) throw new BizException("用户名或密码错误");
        if (!"APPROVED".equals(user.getStatus())) throw new BizException("账号未审核通过");
        return new LoginResponse(jwtUtil.generateToken(user.getId(), user.getRole()), user.getId(), user.getRole());
    }

    @Override
    public List<AdminUserResponse> listUsers() {
        return userMapper.selectList(null).stream().map(user -> {
            AdminUserResponse response = AdminUserResponse.from(user);
            if ("MERCHANT".equals(user.getRole())) {
                MerchantProfile profile = merchantProfileMapper.selectOne(
                        new LambdaQueryWrapper<MerchantProfile>().eq(MerchantProfile::getUserId, user.getId())
                );
                if (profile != null) {
                    response.setBusinessLicenseImage(profile.getBusinessLicenseImage());
                    response.setIdCardImage(profile.getIdCardImage());
                }
            }
            return response;
        }).toList();
    }

    @Override
    public void auditUser(Long userId, String status) {
        User user = userMapper.selectById(userId);
        if (user == null) throw new BizException("用户不存在");
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) throw new BizException("状态非法");
        user.setStatus(status);
        userMapper.updateById(user);
    }

    @Override
    public void updateUser(Long userId, UserUpdateRequest request) {
        User user = userMapper.selectById(userId);
        if (user == null) throw new BizException("用户不存在");
        if (request.getRealName() != null) user.setRealName(request.getRealName());
        if (request.getPhone() != null) user.setPhone(request.getPhone());
        if (request.getEmail() != null) user.setEmail(request.getEmail());
        if (request.getCity() != null) user.setCity(request.getCity());
        if (request.getGender() != null) user.setGender(request.getGender());
        if (request.getBankAccount() != null) user.setBankAccount(request.getBankAccount());
        if (request.getStatus() != null) user.setStatus(request.getStatus());
        if (request.getMerchantLevel() != null && "MERCHANT".equals(user.getRole())) user.setMerchantLevel(request.getMerchantLevel());
        userMapper.updateById(user);
    }

    @Override
    public void deleteUser(Long userId) {
        userMapper.deleteById(userId);
    }
}
