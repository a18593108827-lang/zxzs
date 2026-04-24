package com.example.hs.service;

import com.example.hs.common.ResultCode;
import com.example.hs.config.DoubaoProperties;
import com.example.hs.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Slf4j
@Service
@RequiredArgsConstructor
public class DoubaoChatClient {

    private final DoubaoProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public String resolveModelId(String modelKey) {
        for (DoubaoProperties.ChatModel m : properties.getChatModels()) {
            if (m.getKey().equals(modelKey)) {
                return m.getModelId();
            }
        }
        throw new BusinessException(ResultCode.BAD_REQUEST, "未知模型: " + modelKey);
    }

    public void stream(String modelId, List<Map<String, Object>> messages,
                       Consumer<String> onDelta) {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "未配置豆包 API Key");
        }
        String base = properties.getBaseUrl();
        if (base != null && base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        Map<String, Object> body = new HashMap<>();
        body.put("model", modelId);
        body.put("messages", messages);
        body.put("stream", true);

        String payload;
        try {
            payload = objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "序列化请求失败");
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(base + "/chat/completions"))
                .timeout(Duration.ofMinutes(5))
                .header("Authorization", "Bearer " + properties.getApiKey())
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        HttpResponse<InputStream> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "调用豆包失败: " + e.getMessage());
        }

        if (response.statusCode() / 100 != 2) {
            String err = readAll(response.body());
            log.error("豆包接口错误 status={} body={}", response.statusCode(), err);
            throw new BusinessException(ResultCode.SYSTEM_ERROR,
                    "豆包接口返回 " + response.statusCode() + ": " + err);
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || !line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if ("[DONE]".equals(data)) {
                    break;
                }
                try {
                    JsonNode node = objectMapper.readTree(data);
                    JsonNode choices = node.path("choices");
                    if (choices.isArray() && choices.size() > 0) {
                        JsonNode delta = choices.get(0).path("delta").path("content");
                        if (!delta.isMissingNode() && !delta.isNull()) {
                            String text = delta.asText();
                            if (!text.isEmpty()) {
                                onDelta.accept(text);
                            }
                        }
                    }
                } catch (Exception ex) {
                    log.warn("解析豆包 SSE 行失败: {}", data, ex);
                }
            }
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "读取豆包流失败: " + e.getMessage());
        }
    }

    private String readAll(InputStream in) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) {
                sb.append(l);
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
