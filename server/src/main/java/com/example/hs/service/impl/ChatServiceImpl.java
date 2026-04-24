package com.example.hs.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.hs.common.ResultCode;
import com.example.hs.config.ChatProperties;
import com.example.hs.config.DoubaoProperties;
import com.example.hs.dto.request.ChatStreamRequest;
import com.example.hs.dto.request.CreateSessionRequest;
import com.example.hs.dto.request.UpdateSessionRequest;
import com.example.hs.dto.response.AttachmentVO;
import com.example.hs.dto.response.ChatModelVO;
import com.example.hs.dto.response.MessageVO;
import com.example.hs.dto.response.SessionVO;
import com.example.hs.entity.ChatMessage;
import com.example.hs.entity.ChatSession;
import com.example.hs.exception.BusinessException;
import com.example.hs.repository.ChatMessageMapper;
import com.example.hs.repository.ChatSessionMapper;
import com.example.hs.service.ChatMemoryService;
import com.example.hs.service.ChatService;
import com.example.hs.service.DoubaoChatClient;
import com.example.hs.service.EmbeddingService;
import com.example.hs.service.KbDatasetService;
import com.example.hs.service.MilvusService;
import com.example.hs.service.MinioStorageService;
import com.example.hs.service.QuotaService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import com.example.hs.util.PdfTextExtractor;

/**
 * 聊天服务实现类
 * 提供会话管理、消息流式传输、附件上传及 RAG 检索增强生成功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final DoubaoProperties doubaoProperties;
    private final ChatProperties chatProperties;
    private final DoubaoChatClient doubaoChatClient;
    private final EmbeddingService embeddingService;
    private final MilvusService milvusService;
    private final MinioStorageService minioStorageService;
    private final QuotaService quotaService;
    private final KbDatasetService kbDatasetService;
    private final ChatMemoryService chatMemoryService;
    private final ObjectMapper om = new ObjectMapper();

    // 用于处理 SSE 异步发送的线程池
    private final ExecutorService executor = new ThreadPoolExecutor(
            5,
            10,
            60L,
            TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(50),
            r -> {
                Thread t = new Thread(r, "chat-sse");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy()
    );


    /**
     * 获取可用的聊天模型列表
     *
     * @return 模型列表
     */
    @Override
    public List<ChatModelVO> listModels() {
        List<ChatModelVO> list = new ArrayList<>();
        for (DoubaoProperties.ChatModel m : doubaoProperties.getChatModels()) {
            list.add(new ChatModelVO(m.getKey(), m.getName()));
        }
        return list;
    }

    /**
     * 获取当前用户的会话列表
     *
     * @return 会话列表
     */
    @Override
    public List<SessionVO> listSessions() {
        Long userId = currentUserId();
        List<ChatSession> rows = sessionMapper.selectList(Wrappers.<ChatSession>lambdaQuery()
                .eq(ChatSession::getUserId, userId)
                .orderByDesc(ChatSession::getId));
        List<SessionVO> list = new ArrayList<>(rows.size());
        for (ChatSession s : rows) {
            list.add(toSessionVO(s));
        }
        return list;
    }

    /**
     * 创建新的聊天会话
     *
     * @param request 创建请求
     * @return 创建的会话信息
     */
    @Override
    public SessionVO createSession(CreateSessionRequest request) {
        Long userId = currentUserId();
        if (request.getModelKey() == null || request.getModelKey().isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "模型不能为空");
        }
        ChatSession s = new ChatSession();
        s.setUserId(userId);
        s.setTitle(request.getTitle() == null || request.getTitle().isBlank() ? "新对话" : request.getTitle());
        s.setModelKey(request.getModelKey());
        List<Long> validIds = kbDatasetService.validateOwnership(request.getDatasetIds());
        s.setDatasetIdsJson(writeJson(validIds));
        sessionMapper.insert(s);
        return toSessionVO(s);
    }

    /**
     * 更新会话信息（标题、模型或数据集）
     *
     * @param id      会话ID
     * @param request 更新请求
     * @return 更新后的会话信息
     */
    @Override
    public SessionVO updateSession(Long id, UpdateSessionRequest request) {
        Long userId = currentUserId();
        ChatSession s = loadOwn(id, userId);
        if (request.getTitle() != null) {
            s.setTitle(request.getTitle());
        }
        if (request.getModelKey() != null) {
            s.setModelKey(request.getModelKey());
        }
        if (request.getDatasetIds() != null) {
            List<Long> validIds = kbDatasetService.validateOwnership(request.getDatasetIds());
            s.setDatasetIdsJson(writeJson(validIds));
        }
        sessionMapper.updateById(s);
        return toSessionVO(s);
    }

    /**
     * 删除会话及其关联的所有消息
     *
     * @param id 会话ID
     */
    @Override
    public void deleteSession(Long id) {
        Long userId = currentUserId();
        ChatSession s = loadOwn(id, userId);
        messageMapper.delete(Wrappers.<ChatMessage>lambdaQuery().eq(ChatMessage::getSessionId, s.getId()));
        sessionMapper.deleteById(s.getId());
        chatMemoryService.evict(s.getId());
    }

    /**
     * 获取指定会话的历史消息列表
     *
     * @param sessionId 会话ID
     * @return 消息列表
     */
    @Override
    public List<MessageVO> listMessages(Long sessionId) {
        Long userId = currentUserId();
        loadOwn(sessionId, userId);
        List<ChatMessage> rows = messageMapper.selectList(Wrappers.<ChatMessage>lambdaQuery()
                .eq(ChatMessage::getSessionId, sessionId)
                .orderByAsc(ChatMessage::getId));
        List<MessageVO> list = new ArrayList<>(rows.size());
        for (ChatMessage m : rows) {
            list.add(toMessageVO(m));
        }
        return list;
    }

    /**
     * 上传聊天附件至 MinIO存储
     *
     * @param file 上传的文件
     * @return 附件信息 VO
     */
    @Override
    public AttachmentVO uploadAttachment(MultipartFile file) {
        Long userId = currentUserId();
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "文件不能为空");
        }
        if (file.getSize() > chatProperties.getMaxAttachmentSize()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "文件过大");
        }
        String filename = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = "";
        int dot = filename.lastIndexOf('.');
        if (dot >= 0) {
            ext = filename.substring(dot);
        }
        // 生成存储路径: chat/{userId}/{date}/{uuid}{ext}
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String objectKey = String.format("chat/%d/%s/%s%s", userId, date,
                UUID.randomUUID().toString().replace("-", ""), ext);
        try (InputStream in = file.getInputStream()) {
            minioStorageService.upload(objectKey, in, file.getSize(), file.getContentType());
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "上传失败: " + e.getMessage());
        }
        AttachmentVO vo = new AttachmentVO();
        vo.setObjectKey(objectKey);
        vo.setFilename(filename);
        vo.setMime(file.getContentType());
        vo.setSize(file.getSize());
        return vo;
    }

    /**
     * 发起流式聊天请求
     * 包含权限校验、配额扣除、RAG 上下文构建、流式响应及异常回滚处理
     *
     * @param request 流式聊天请求
     * @return SSE Emitter
     */
    @Override
    public SseEmitter stream(ChatStreamRequest request) {
        SseEmitter emitter = new SseEmitter(5 * 60 * 1000L);
        Long userId;
        ChatSession session;
        String modelId;
        List<Long> datasetIds;
        String userContent;
        try {
            userId = currentUserId();
            if (request.getSessionId() == null) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "会话ID不能为空");
            }
            session = loadOwn(request.getSessionId(), userId);
            String modelKey = request.getModelKey() != null ? request.getModelKey() : session.getModelKey();
            modelId = doubaoChatClient.resolveModelId(modelKey);
            List<Long> rawDatasetIds = request.getDatasetIds() != null
                    ? request.getDatasetIds() : parseLongList(session.getDatasetIdsJson());
            datasetIds = kbDatasetService.validateOwnership(rawDatasetIds);
            boolean sessionChanged = false;
            if (request.getDatasetIds() != null) {
                session.setDatasetIdsJson(writeJson(datasetIds));
                sessionChanged = true;
            }
            if (request.getModelKey() != null && !request.getModelKey().equals(session.getModelKey())) {
                session.setModelKey(request.getModelKey());
                sessionChanged = true;
            }
            if (sessionChanged) {
                sessionMapper.updateById(session);
            }
            userContent = request.getContent() == null ? "" : request.getContent();
            if (userContent.isBlank() && (request.getAttachments() == null || request.getAttachments().isEmpty())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "内容不能为空");
            }
            quotaService.tryConsume(userId, 1);
        } catch (Exception e) {
            log.warn("对话流前置校验失败: {}", e.getMessage());
            try {
                emitter.send(SseEmitter.event().name("error").data(e.getMessage()));
            } catch (IOException ignore) {
            }
            emitter.complete();
            return emitter;
        }

        // 保存用户消息
        ChatMessage userMsg = new ChatMessage();
        userMsg.setSessionId(session.getId());
        userMsg.setRole("user");
        userMsg.setContent(userContent);
        userMsg.setAttachmentsJson(writeJson(request.getAttachments()));
        userMsg.setTokenCount(userContent.length());
        messageMapper.insert(userMsg);
        chatMemoryService.append(session.getId(), "user", userContent, userMsg.getAttachmentsJson());

        // 如果是新会话且标题为默认值，则根据首条消息内容自动生成标题
        if (session.getTitle() == null || session.getTitle().isBlank() || "新对话".equals(session.getTitle())) {
            String newTitle = userContent.length() > 20 ? userContent.substring(0, 20) : userContent;
            if (!newTitle.isBlank()) {
                session.setTitle(newTitle);
                sessionMapper.updateById(session);
            }
        }

        final ChatSession finalSession = session;
        final List<Long> finalDatasetIds = datasetIds;
        final String finalUserContent = userContent;
        final String finalModelId = modelId;
        final Long finalUserId = userId;
        executor.submit(() -> {
            StringBuilder full = new StringBuilder();
            try {
                List<Map<String, Object>> messages = buildMessages(finalSession, finalDatasetIds, finalUserContent);
                doubaoChatClient.stream(finalModelId, messages, delta -> {
                    full.append(delta);
                    try {
                        emitter.send(SseEmitter.event()
                                .name("message")
                                .data(Map.of("delta", delta)));
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                });
                ChatMessage asst = new ChatMessage();
                asst.setSessionId(finalSession.getId());
                asst.setRole("assistant");
                asst.setContent(full.toString());
                asst.setTokenCount(full.length());
                messageMapper.insert(asst);
                chatMemoryService.append(finalSession.getId(), "assistant", asst.getContent(), null);
                emitter.send(SseEmitter.event().name("done").data(Map.of("messageId", asst.getId())));
                emitter.complete();
            } catch (Exception e) {
                log.error("对话流失败", e);
                try {
                    quotaService.refund(finalUserId, 1);
                } catch (Exception ignore) {
                }
                try {
                    emitter.send(SseEmitter.event().name("error").data(e.getMessage()));
                } catch (IOException ignore) {
                }
                emitter.complete();
            }
        });
        return emitter;
    }

    /**
     * 构建发送给大模型的完整消息列表
     * 包括 System Prompt、RAG 检索上下文以及历史对话记录
     *
     * @param session     当前会话
     * @param datasetIds  关联的数据集 ID 列表
     * @param userContent 用户当前输入内容
     * @return 消息列表
     */
    private List<Map<String, Object>> buildMessages(ChatSession session, List<Long> datasetIds, String userContent) {
        List<Map<String, Object>> messages = new ArrayList<>();

        // 1. RAG 检索增强
        String ragContext = "";
        if (datasetIds != null && !datasetIds.isEmpty() && !userContent.isBlank()) {
            try {
                // 对用户问题进行向量化
                List<float[]> emb = embeddingService.embed(List.of(userContent));
                if (!emb.isEmpty()) {
                    // 在 Milvus 中检索相关片段
                    List<MilvusService.SearchHit> hits = milvusService.search(
                            emb.get(0), datasetIds,
                            chatProperties.getRagTopK(),
                            chatProperties.getRagScoreThreshold());
                    if (!hits.isEmpty()) {
                        StringBuilder sb = new StringBuilder();
                        int max = chatProperties.getMaxContextChars();
                        for (int i = 0; i < hits.size(); i++) {
                            String seg = "[" + (i + 1) + "] " + hits.get(i).getContent() + "\n\n";
                            // 控制上下文总长度不超过限制
                            if (sb.length() + seg.length() > max) {
                                break;
                            }
                            sb.append(seg);
                        }
                        ragContext = sb.toString();
                    }
                }
            } catch (Exception e) {
                log.warn("RAG 检索失败: {}", e.getMessage());
            }
        }

        // 2. 构建 System Prompt
        StringBuilder system = new StringBuilder("你是专业学科指导教师，需依托内置知识库，围绕用户学习目标开展循序渐进的教学引导。通过逐步提问了解用户基础与需求，结合知识库内容分阶段梳理知识、构建知识体系，不一次性输出过量信息，以结构化、递进式方式辅助用户系统学习。" +
                "内容严谨准确，基于可靠知识逻辑，不传递错误信息");
        if (!ragContext.isEmpty()) {
            system.append("\n\n以下是可能相关的参考资料，若与问题相关请据此回答并在答案后标注引用序号：\n")
                    .append(ragContext);
        }
        messages.add(Map.of("role", "system", "content", system.toString()));

        // 3. 加载历史对话记录（优先从 Redis 缓存读取，未命中则回源 MySQL 并回填）
        List<ChatMessage> history = chatMemoryService.loadRecent(
                session.getId(), chatProperties.getHistoryWindow() + 1);
        // 找到最后一条 user 消息的位置，仅对其处理附件（图片走多模态，文档抽取文本）
        int lastUserIdx = -1;
        for (int i = history.size() - 1; i >= 0; i--) {
            if ("user".equals(history.get(i).getRole())) {
                lastUserIdx = i;
                break;
            }
        }
        for (int i = 0; i < history.size(); i++) {
            ChatMessage m = history.get(i);
            if (!"user".equals(m.getRole()) && !"assistant".equals(m.getRole())) {
                continue;
            }
            String text = m.getContent() == null ? "" : m.getContent();
            if (i == lastUserIdx && m.getAttachmentsJson() != null && !m.getAttachmentsJson().isBlank()) {
                Map<String, Object> msg = buildUserMessageWithAttachments(text, m.getAttachmentsJson());
                if (msg != null) {
                    messages.add(msg);
                    continue;
                }
            }
            messages.add(Map.of("role", m.getRole(), "content", text));
        }
        return messages;
    }

    /**
     * 把用户消息的附件合并到消息内容中：
     * - 图片：以 base64 data URL 形式传给多模态模型
     * - 文本/PDF/Office：抽取文本拼到用户消息前
     */
    private Map<String, Object> buildUserMessageWithAttachments(String text, String attachmentsJson) {
        List<AttachmentVO> atts;
        try {
            atts = om.readValue(attachmentsJson, new TypeReference<List<AttachmentVO>>() {
            });
        } catch (Exception e) {
            return null;
        }
        if (atts == null || atts.isEmpty()) {
            return null;
        }
        List<Map<String, Object>> parts = new ArrayList<>();
        StringBuilder extraText = new StringBuilder();
        for (AttachmentVO a : atts) {
            String mime = a.getMime() == null ? "" : a.getMime();
            if (mime.startsWith("image/")) {
                String dataUrl = loadAsDataUrl(a.getObjectKey(), mime);
                if (dataUrl != null) {
                    Map<String, Object> img = new HashMap<>();
                    img.put("type", "image_url");
                    img.put("image_url", Map.of("url", dataUrl));
                    parts.add(img);
                }
            } else if (PdfTextExtractor.isSupported(a.getFilename())) {
                String docText = loadAsText(a.getObjectKey());
                if (docText != null && !docText.isBlank()) {
                    int max = Math.max(2000, chatProperties.getMaxContextChars() / 2);
                    if (docText.length() > max) {
                        docText = docText.substring(0, max);
                    }
                    extraText.append("\n\n[用户上传文件: ").append(a.getFilename()).append("]\n")
                            .append(docText);
                }
            } else {
                extraText.append("\n\n[用户上传文件: ").append(a.getFilename()).append("]（无法解析其内容）");
            }
        }
        String finalText = (text == null ? "" : text) + extraText;
        if (parts.isEmpty()) {
            return Map.of("role", "user", "content", finalText);
        }
        Map<String, Object> textPart = new HashMap<>();
        textPart.put("type", "text");
        textPart.put("text", finalText.isBlank() ? "请结合上方图片回答。" : finalText);
        parts.add(0, textPart);
        return Map.of("role", "user", "content", parts);
    }

    /**
     * 从 MinIO 读取对象并转换为 base64 data URL
     */
    private String loadAsDataUrl(String objectKey, String mime) {
        try (InputStream in = minioStorageService.download(objectKey);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            String b64 = Base64.getEncoder().encodeToString(out.toByteArray());
            return "data:" + mime + ";base64," + b64;
        } catch (Exception e) {
            log.warn("读取图片附件失败 key={}: {}", objectKey, e.getMessage());
            return null;
        }
    }

    /**
     * 从 MinIO 读取对象并抽取文本
     */
    private String loadAsText(String objectKey) {
        try (InputStream in = minioStorageService.download(objectKey)) {
            return PdfTextExtractor.extract(in);
        } catch (Exception e) {
            log.warn("抽取附件文本失败 key={}: {}", objectKey, e.getMessage());
            return null;
        }
    }

    /**
     * 获取当前登录用户 ID
     *
     * @return 用户 ID
     */
    private Long currentUserId() {
        return Long.parseLong(StpUtil.getLoginId().toString());
    }

    /**
     * 加载并校验会话所有权
     *
     * @param id     会话 ID
     * @param userId 用户 ID
     * @return 会话实体
     */
    private ChatSession loadOwn(Long id, Long userId) {
        ChatSession s = sessionMapper.selectById(id);
        if (s == null || !s.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "会话不存在");
        }
        return s;
    }

    /**
     * 将会话实体转换为 VO
     *
     * @param s 会话实体
     * @return 会话 VO
     */
    private SessionVO toSessionVO(ChatSession s) {
        SessionVO vo = new SessionVO();
        vo.setId(s.getId());
        vo.setTitle(s.getTitle());
        vo.setModelKey(s.getModelKey());
        vo.setDatasetIds(parseLongList(s.getDatasetIdsJson()));
        vo.setCreatedAt(s.getCreatedAt());
        return vo;
    }

    /**
     * 将消息实体转换为 VO
     *
     * @param m 消息实体
     * @return 消息 VO
     */
    private MessageVO toMessageVO(ChatMessage m) {
        MessageVO vo = new MessageVO();
        vo.setId(m.getId());
        vo.setSessionId(m.getSessionId());
        vo.setRole(m.getRole());
        vo.setContent(m.getContent());
        vo.setCreatedAt(m.getCreatedAt());
        vo.setAttachments(parseAttachments(m.getAttachmentsJson()));
        return vo;
    }

    /**
     * 解析 JSON 字符串为 Long 列表
     *
     * @param json JSON 字符串
     * @return Long 列表
     */
    private List<Long> parseLongList(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return om.readValue(json, new TypeReference<List<Long>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /**
     * 解析 JSON 字符串为附件 VO 列表
     *
     * @param json JSON 字符串
     * @return 附件 VO 列表
     */
    private List<AttachmentVO> parseAttachments(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return om.readValue(json, new TypeReference<List<AttachmentVO>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /**
     * 将对象序列化为 JSON 字符串
     *
     * @param o 待序列化对象
     * @return JSON 字符串
     */
    private String writeJson(Object o) {
        if (o == null) {
            return null;
        }
        try {
            return om.writeValueAsString(o);
        } catch (Exception e) {
            return null;
        }
    }
}
