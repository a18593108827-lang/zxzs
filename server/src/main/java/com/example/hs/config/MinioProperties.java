package com.example.hs.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * MinIO 配置属性类
 * 用于映射 application.yml 中 minio 前缀下的配置项
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "minio")
public class MinioProperties {
    /**
     * MinIO 服务地址
     */
    private String endpoint;

    /**
     * 访问密钥 (Access Key)
     */
    private String accessKey;

    /**
     * 秘密密钥 (Secret Key)
     */
    private String secretKey;

    /**
     * 默认存储桶名称
     */
    private String bucket;
}
