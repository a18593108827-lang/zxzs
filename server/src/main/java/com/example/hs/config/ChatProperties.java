package com.example.hs.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 聊天相关配置属性
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "chat")
public class ChatProperties {
    /**
     * 历史消息窗口大小
     */
    private int historyWindow = 10;

    /**
     * RAG检索返回的最大文档数量
     */
    private int ragTopK = 5;

    /**
     * RAG检索相似度分数阈值
     */
    private double ragScoreThreshold = 0.3;

    /**
     * 最大上下文字符数
     */
    private int maxContextChars = 6000;

    /**
     * 最大附件大小（字节），默认20MB
     */
    private int maxAttachmentSize = 20 * 1024 * 1024;

    /**
     * 会话记忆缓存 TTL（秒），默认 7 天
     */
    private long memoryTtlSeconds = 7 * 24 * 3600L;

    /**
     * 会话记忆缓存最大条数，超出时 LTRIM 裁剪
     */
    private int memoryCacheSize = 40;
}
