package com.example.hs.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Milvus 配置属性类
 * 用于绑定 application.yml 或 application.properties 中以 "milvus" 为前缀的配置项
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "milvus")
public class MilvusProperties {

    /**
     * Milvus 服务器主机地址
     */
    private String host;

    /**
     * Milvus 服务器端口号
     */
    private Integer port;

    /**
     * Milvus 集合名称
     */
    private String collection;

    /**
     * 向量维度
     */
    private Integer dim;
}
