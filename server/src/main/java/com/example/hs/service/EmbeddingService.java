package com.example.hs.service;

import com.example.hs.common.ResultCode;
import com.example.hs.config.DoubaoProperties;
import com.example.hs.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 嵌入服务类，用于将文本转换为向量表示。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmbeddingService {

    /**
     * 豆包配置属性
     */
    private final DoubaoProperties properties;

    /**
     * 向量维度，默认值为2048
     */
    @Value("${milvus.dim:1024}")
    private int dim;

    /**
     * 创建并返回一个配置好的RestClient实例
     *
     * @return 配置好的RestClient实例
     */
    private RestClient client() {
        return RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .defaultHeader("Authorization", "Bearer " + properties.getApiKey())
                .build();
    }

    // ... existing code ...

    /**
     * 将文本列表转换为向量数组列表
     *
     * @param texts 待转换的文本列表
     * @return 转换后的向量数组列表
     */
    @SuppressWarnings("unchecked")
    public List<float[]> embed(List<String> texts) {
        // 检查输入文本列表是否为空
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        // 检查API Key是否已配置
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "未配置豆包 API Key");
        }

        // 构建请求端点URL
        String base = properties.getBaseUrl();
        if (base != null && base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        URI endpoint = URI.create(base + "/embeddings/multimodal");

        // 存储结果的列表
        List<float[]> result = new ArrayList<>(texts.size());
        // 遍历每个文本进行向量化处理
        for (String text : texts) {
            // 构建请求体
            Map<String, Object> body = Map.of(
                    "model", properties.getEmbeddingModel(),
                    "input", List.of(Map.of("type", "text", "text", text)),
                    "dimensions", dim,
                    "encoding_format", "float");

            Map<String, Object> response;
            try {
                // 发送POST请求获取嵌入向量
                response = client().post()
                        .uri(endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(Map.class);
            } catch (org.springframework.web.client.HttpClientErrorException e) {
                // 处理HTTP客户端错误
                String errorMsg = String.format("豆包 API 调用失败 [%d]: %s",
                        e.getStatusCode().value(), e.getResponseBodyAsString());
                log.error(errorMsg, e);
                throw new BusinessException(ResultCode.SYSTEM_ERROR, errorMsg);
            } catch (Exception e) {
                // 处理其他异常
                log.error("调用豆包 embedding 失败", e);
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "调用 embedding 服务失败: " + e.getMessage());
            }
            // 检查响应是否为空
            if (response == null) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "embedding 服务返回为空");
            }

            // 解析响应数据中的嵌入向量
            Object dataObj = response.get("data");
            List<Number> emb = null;
            if (dataObj instanceof Map<?, ?> dataMap) {
                Object e = dataMap.get("embedding");
                if (e instanceof List<?> list) {
                    emb = (List<Number>) list;
                }
            } else if (dataObj instanceof List<?> dataList && !dataList.isEmpty()
                    && dataList.get(0) instanceof Map<?, ?> first) {
                Object e = first.get("embedding");
                if (e instanceof List<?> list) {
                    emb = (List<Number>) list;
                }
            }
            // 检查是否成功获取到嵌入向量
            if (emb == null) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR, "embedding 服务返回数据异常");
            }

            // 将Number列表转换为float数组
            float[] vec = new float[emb.size()];
            for (int i = 0; i < emb.size(); i++) {
                vec[i] = emb.get(i).floatValue();
            }
            result.add(vec);
        }
        return result;
    }
}

