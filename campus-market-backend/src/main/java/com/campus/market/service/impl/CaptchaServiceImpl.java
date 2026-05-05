package com.campus.market.service.impl;

import com.campus.market.common.BizException;
import com.campus.market.service.CaptchaService;
import com.wf.captcha.SpecCaptcha;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CaptchaServiceImpl implements CaptchaService {

    private record CaptchaEntry(String code, Instant expireAt) {}
    private final Map<String, CaptchaEntry> cache = new ConcurrentHashMap<>();

    @Override
    public String generate(String captchaId) {
        String id = (captchaId == null || captchaId.isBlank()) ? UUID.randomUUID().toString() : captchaId;

        // 使用 EasyCaptcha 生成验证码：宽130、高48、5位字符
        SpecCaptcha specCaptcha = new SpecCaptcha(130, 48, 5);
        // 设置字符类型：数字和大写字母混合
        specCaptcha.setCharType(SpecCaptcha.TYPE_NUM_AND_UPPER);

        String code = specCaptcha.text().toLowerCase();
        cache.put(id, new CaptchaEntry(code, Instant.now().plusSeconds(300)));

        // toBase64() 默认带 data:image/png;base64, 前缀
        return specCaptcha.toBase64();
    }

    @Override
    public void verify(String captchaId, String code) {
        if (captchaId == null || code == null) throw new BizException("验证码不能为空");
        CaptchaEntry entry = cache.remove(captchaId);
        if (entry == null || Instant.now().isAfter(entry.expireAt())) throw new BizException("验证码已过期");
        if (!entry.code().equalsIgnoreCase(code.trim())) throw new BizException("验证码错误");
    }
}
