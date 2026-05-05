package com.campus.market.service.impl;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.campus.market.common.BizException;
import com.campus.market.service.OssService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Objects;
import java.util.UUID;

@Service
public class AliyunOssServiceImpl implements OssService {

    @Value("${aliyun.oss.endpoint}")
    private String endpoint;
    @Value("${aliyun.oss.access-key-id}")
    private String accessKeyId;
    @Value("${aliyun.oss.access-key-secret}")
    private String accessKeySecret;
    @Value("${aliyun.oss.bucket-name}")
    private String bucketName;

    @Override
    public String upload(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) throw new BizException("上传文件不能为空");
        if (isBlank(endpoint) || isBlank(accessKeyId) || isBlank(accessKeySecret) || isBlank(bucketName)) {
            throw new BizException("OSS配置不完整，请先配置环境变量");
        }
        String ext = "";
        String name = Objects.requireNonNullElse(file.getOriginalFilename(), "");
        int idx = name.lastIndexOf('.');
        if (idx >= 0) ext = name.substring(idx);
        String objectKey = (folder == null || folder.isBlank() ? "common" : folder.trim()) + "/" + UUID.randomUUID() + ext;
        OSS client = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
        try {
            client.putObject(bucketName, objectKey, file.getInputStream());
            return "https://" + bucketName + "." + endpoint + "/" + objectKey;
        } catch (Exception ex) {
            throw new BizException("上传失败: " + ex.getMessage());
        } finally {
            client.shutdown();
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
