package com.campus.market.controller;

import com.campus.market.common.ApiResponse;
import com.campus.market.service.CaptchaService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/captcha")
public class CaptchaController {

    private final CaptchaService captchaService;

    public CaptchaController(CaptchaService captchaService) {
        this.captchaService = captchaService;
    }

    @GetMapping("/generate")
    public ApiResponse<Map<String, String>> generate(@RequestParam(required = false) String captchaId) {
        String id = (captchaId == null || captchaId.isBlank()) ? UUID.randomUUID().toString() : captchaId;
        String imageBase64 = captchaService.generate(id);
        return ApiResponse.ok(Map.of("captchaId", id, "imageBase64", imageBase64));
    }
}
