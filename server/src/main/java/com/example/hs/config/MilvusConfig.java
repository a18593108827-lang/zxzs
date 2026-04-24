package com.example.hs.config;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Milvus 配置类
 * 用于创建和配置 Milvus 客户端连接
 */
@Configuration
@RequiredArgsConstructor
public class MilvusConfig {

    private final MilvusProperties properties;

    /**
     * 创建 Milvus 服务客户端 Bean
     *
     * @return MilvusServiceClient 实例
     */
    @Bean(destroyMethod = "close")
    public MilvusServiceClient milvusClient() {
        return new MilvusServiceClient(ConnectParam.newBuilder()
                .withHost(properties.getHost())
                .withPort(properties.getPort())
                .build());
    }
}
