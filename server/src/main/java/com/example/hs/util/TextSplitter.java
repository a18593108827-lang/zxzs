package com.example.hs.util;

import java.util.ArrayList;
import java.util.List;

/**
 * 文本分割工具类，用于将长文本按指定大小和重叠度进行切片。
 */
public final class TextSplitter {

    private TextSplitter() {
    }

    /**
     * 将文本分割成固定大小的片段，支持片段间重叠。
     *
     * @param text      待分割的原始文本
     * @param chunkSize 每个片段的字符长度
     * @param overlap   相邻片段之间的重叠字符数
     * @return 分割后的文本片段列表
     */
    public static List<String> split(String text, int chunkSize, int overlap) {
        List<String> result = new ArrayList<>();
        // 处理空值情况
        if (text == null) {
            return result;
        }
        // 标准化文本：将多个空白字符替换为单个空格，并去除首尾空白
        String normalized = text.replaceAll("\\s+", " ").trim();
        if (normalized.isEmpty()) {
            return result;
        }
        int len = normalized.length();
        // 计算步长，确保至少为1，防止死循环
        int step = Math.max(1, chunkSize - overlap);
        for (int start = 0; start < len; start += step) {
            // 计算当前片段的结束位置
            int end = Math.min(len, start + chunkSize);
            result.add(normalized.substring(start, end));
            // 如果已到达文本末尾，则退出循环
            if (end == len) {
                break;
            }
        }
        return result;
    }
}
