package com.campus.market.service;

public interface CaptchaService {
    String generate(String captchaId);
    void verify(String captchaId, String code);
}
