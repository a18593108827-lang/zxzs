package com.example.hs.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.hs.config.ChatProperties;
import com.example.hs.entity.ChatMessage;
import com.example.hs.repository.ChatMessageMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 聊天记忆服务
 * 负责管理聊天会话的历史消息，支持基于 Redis 的缓存和数据库持久化。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMemoryService {

    /** Redis Key 前缀 */
    private static final String KEY_PREFIX = "chat:mem:";

    private final StringRedisTemplate redis;
    private final ChatMessageMapper messageMapper;
    private final ChatProperties chatProperties;
    private final ObjectMapper om = new ObjectMapper();

    /**
     * 追加一条消息到聊天记忆中
     *
     * @param sessionId      会话 ID
     * @param role           角色 (user/assistant/system)
     * @param content        消息内容
     * @param attachmentsJson 附件信息 JSON 字符串
     */
    public void append(Long sessionId, String role, String content, String attachmentsJson) {
        if (sessionId == null) {
            return;
        }
        String k = key(sessionId);
        try {
            // 序列化为 JSON 并推入 Redis 列表右侧
            String json = toJson(role, content, attachmentsJson);
            redis.opsForList().rightPush(k, json);
            // 保留最近的 N 条消息，防止内存溢出
            redis.opsForList().trim(k, -chatProperties.getMemoryCacheSize(), -1);
            // 设置过期时间
            redis.expire(k, Duration.ofSeconds(chatProperties.getMemoryTtlSeconds()));
        } catch (Exception e) {
            log.warn("Redis 记忆写入失败 sessionId={}: {}", sessionId, e.getMessage());
        }
    }

    /**
     * 加载最近的历史消息
     * 优先从 Redis 缓存读取，若缓存缺失则从数据库加载并回填缓存。
     *
     * @param sessionId 会话 ID
     * @param limit     需要加载的消息数量
     * @return 历史消息列表，按时间正序排列
     */
    public List<ChatMessage> loadRecent(Long sessionId, int limit) {
        String k = key(sessionId);
        try {
            // 尝试从 Redis 获取最近的消息
            List<String> raw = redis.opsForList().range(k, -limit, -1);
            if (raw != null && !raw.isEmpty()) {
                List<ChatMessage> list = new ArrayList<>(raw.size());
                for (String s : raw) {
                    ChatMessage m = fromJson(s);
                    if (m != null) {
                        list.add(m);
                    }
                }
                // 如果缓存中有有效数据，直接返回
                if (!list.isEmpty()) {
                    return list;
                }
            }
        } catch (Exception e) {
            log.warn("Redis 记忆读取失败 sessionId={}: {}", sessionId, e.getMessage());
        }

        // 缓存未命中或读取失败，从数据库加载
        List<ChatMessage> history = messageMapper.selectList(Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, sessionId)
                .orderByDesc(ChatMessage::getId)
                .last("limit " + limit));
        // 数据库查询结果是倒序的，需要反转为正序以符合聊天上下文顺序
        Collections.reverse(history);

        // 将数据库加载的数据回填到 Redis 缓存
        if (!history.isEmpty()) {
            try {
                redis.delete(k);
                for (ChatMessage m : history) {
                    redis.opsForList().rightPush(k, toJson(m.getRole(), m.getContent(), m.getAttachmentsJson()));
                }
                redis.opsForList().trim(k, -chatProperties.getMemoryCacheSize(), -1);
                redis.expire(k, Duration.ofSeconds(chatProperties.getMemoryTtlSeconds()));
            } catch (Exception e) {
                log.warn("Redis 记忆回填失败 sessionId={}: {}", sessionId, e.getMessage());
            }
        }
        return history;
    }

    /**
     * 清除指定会话的聊天记忆（包括缓存）
     *
     * @param sessionId 会话 ID
     */
    public void evict(Long sessionId) {
        if (sessionId == null) {
            return;
        }
        try {
            redis.delete(key(sessionId));
        } catch (Exception e) {
            log.warn("Redis 记忆清除失败 sessionId={}: {}", sessionId, e.getMessage());
        }
    }

    /**
     * 生成 Redis Key
     */
    private String key(Long sessionId) {
        return KEY_PREFIX + sessionId;
    }

    /**
     * 将消息字段序列化为 JSON 字符串
     */
    private String toJson(String role, String content, String attachmentsJson) throws Exception {
        return om.writeValueAsString(Map.of(
                "role", role == null ? "" : role,
                "content", content == null ? "" : content,
                "attachmentsJson", attachmentsJson == null ? "" : attachmentsJson
        ));
    }

    /**
     * 将 JSON 字符串反序列化为 ChatMessage 对象
     */
    private ChatMessage fromJson(String s) {
        try {
            Map<String, String> map = om.readValue(s, new TypeReference<Map<String, String>>() {
            });
            ChatMessage m = new ChatMessage();
            m.setRole(map.get("role"));
            m.setContent(map.get("content"));
            String att = map.get("attachmentsJson");
            m.setAttachmentsJson(att == null || att.isBlank() ? null : att);
            return m;
        } catch (Exception e) {
            return null;
        }
    }
}
