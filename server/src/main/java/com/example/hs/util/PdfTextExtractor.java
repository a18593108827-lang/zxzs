package com.example.hs.util;

import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;

import java.io.InputStream;
import java.util.Set;

/**
 * PDF 及多种格式文件文本提取工具类
 * 基于 Apache Tika 实现，支持 PDF、Office 文档、文本等多种格式的文本提取
 */
public final class PdfTextExtractor {

    /**
     * Tika 实例，用于文件解析
     */
    private static final Tika TIKA = new Tika();

    static {
        // 设置最大字符串长度为无限制，以支持大文件解析
        TIKA.setMaxStringLength(-1);
    }

    /**
     * 支持的文件扩展名集合
     * 包括：PDF、纯文本、Markdown、Word、Excel、PowerPoint、HTML、RTF、CSV、JSON、XML 等
     */
    public static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
            "pdf", "txt", "md", "markdown",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "html", "htm", "rtf", "csv", "json", "xml"
    );

    /**
     * 私有构造函数，防止实例化
     */
    private PdfTextExtractor() {
    }

    /**
     * 检查文件是否受支持
     *
     * @param filename 文件名（包含扩展名）
     * @return 如果文件扩展名在支持列表中则返回 true，否则返回 false
     */
    public static boolean isSupported(String filename) {
        if (filename == null) {
            return false;
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return false;
        }
        return SUPPORTED_EXTENSIONS.contains(filename.substring(dot + 1).toLowerCase());
    }

    /**
     * 从输入流中提取文本内容
     *
     * @param input 文件输入流
     * @return 提取的文本内容
     * @throws Exception 当文件解析失败时抛出异常
     */
    public static String extract(InputStream input) throws Exception {
        try {
            return TIKA.parseToString(input);
        } catch (TikaException e) {
            throw new Exception("文件解析失败: " + e.getMessage(), e);
        }
    }
}
