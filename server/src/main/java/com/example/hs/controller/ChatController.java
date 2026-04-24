package com.example.hs.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.example.hs.common.Result;
import com.example.hs.dto.request.ChatStreamRequest;
import com.example.hs.dto.request.CreateSessionRequest;
import com.example.hs.dto.request.UpdateSessionRequest;
import com.example.hs.dto.response.AttachmentVO;
import com.example.hs.dto.response.ChatModelVO;
import com.example.hs.dto.response.MessageVO;
import com.example.hs.dto.response.SessionVO;
import com.example.hs.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 聊天控制器
 * 提供聊天会话管理、消息查询、文件上传及流式对话接口
 */
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@SaCheckLogin
public class ChatController {

    private final ChatService chatService;

    /**
     * 获取可用的聊天模型列表
     *
     * @return 聊天模型列表
     */
    @GetMapping("/models")
    public Result<List<ChatModelVO>> models() {
        return Result.success(chatService.listModels());
    }

    /**
     * 获取当前用户的会话列表
     *
     * @return 会话列表
     */
    @GetMapping("/sessions")
    public Result<List<SessionVO>> listSessions() {
        return Result.success(chatService.listSessions());
    }

    /**
     * 创建新的聊天会话
     *
     * @param request 创建会话请求参数
     * @return 新创建的会话信息
     */
    @PostMapping("/sessions")
    public Result<SessionVO> createSession(@RequestBody CreateSessionRequest request) {
        return Result.success(chatService.createSession(request));
    }

    /**
     * 更新指定会话的信息
     *
     * @param id      会话ID
     * @param request 更新会话请求参数
     * @return 更新后的会话信息
     */
    @PutMapping("/sessions/{id}")
    public Result<SessionVO> updateSession(@PathVariable Long id,
                                           @RequestBody UpdateSessionRequest request) {
        return Result.success(chatService.updateSession(id, request));
    }

    /**
     * 删除指定会话
     *
     * @param id 会话ID
     * @return 操作结果
     */
    @DeleteMapping("/sessions/{id}")
    public Result<Void> deleteSession(@PathVariable Long id) {
        chatService.deleteSession(id);
        return Result.success();
    }

    /**
     * 获取指定会话的消息历史
     *
     * @param id 会话ID
     * @return 消息列表
     */
    @GetMapping("/sessions/{id}/messages")
    public Result<List<MessageVO>> listMessages(@PathVariable Long id) {
        return Result.success(chatService.listMessages(id));
    }

    /**
     * 上传附件文件
     *
     * @param file 上传的文件
     * @return 附件信息
     */
    @PostMapping("/upload")
    public Result<AttachmentVO> upload(@RequestParam("file") MultipartFile file) {
        return Result.success(chatService.uploadAttachment(file));
    }

    /**
     * 发起流式聊天请求
     *
     * @param request 流式聊天请求参数
     * @return SSE发射器
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestBody ChatStreamRequest request) {
        return chatService.stream(request);
    }
}
