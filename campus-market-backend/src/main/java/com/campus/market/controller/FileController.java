package com.campus.market.controller;

import com.campus.market.common.ApiResponse;
import com.campus.market.service.OssService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final OssService ossService;

    public FileController(OssService ossService) {
        this.ossService = ossService;
    }

    @PostMapping("/upload")
    public ApiResponse<Map<String, String>> upload(@RequestParam("file") MultipartFile file,
                                                   @RequestParam(defaultValue = "common") String folder) {
        String url = ossService.upload(file, folder);
        return ApiResponse.ok(Map.of("url", url));
    }
}
