package com.example.hs.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 知识库配置属性类
 * 用于映射 application.yml 中 kb 前缀下的配置项
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "kb")
public class KbProperties {

    /**
     * 文本分块大小，默认值为 500
     */
    private Integer chunkSize = 500;

    /**
     * 文本分块重叠大小，默认值为 50
     */
    private Integer chunkOverlap = 50;
}
