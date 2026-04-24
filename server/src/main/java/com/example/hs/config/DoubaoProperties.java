package com.example.hs.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * 豆包大模型配置属性类
 * 用于映射 application.yml 中 doubao 前缀的配置项
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "doubao")
public class DoubaoProperties {

    /**
     * API 密钥
     */
    private String apiKey;

    /**
     * 基础 URL 地址
     */
    private String baseUrl;

    /**
     * 嵌入模型名称
     */
    private String embeddingModel;

    /**
     * 嵌入接口端点路径，默认为 /embeddings
     */
    private String embeddingEndpoint = "/embeddings";

    /**
     * 聊天模型列表配置
     */
    private List<ChatModel> chatModels = new ArrayList<>();

    /**
     * 聊天模型内部静态类
     */
    @Data
    public static class ChatModel {
        /**
         * 模型密钥
         */
        private String key;

        /**
         * 模型显示名称
         */
        private String name;

        /**
         * 模型唯一标识 ID
         */
        private String modelId;
    }
}
