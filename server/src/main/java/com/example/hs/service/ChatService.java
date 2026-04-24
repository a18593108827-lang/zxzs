package com.example.hs.service;

import com.example.hs.dto.request.ChatStreamRequest;
import com.example.hs.dto.request.CreateSessionRequest;
import com.example.hs.dto.request.UpdateSessionRequest;
import com.example.hs.dto.response.AttachmentVO;
import com.example.hs.dto.response.ChatModelVO;
import com.example.hs.dto.response.MessageVO;
import com.example.hs.dto.response.SessionVO;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

public interface ChatService {

    List<ChatModelVO> listModels();

    List<SessionVO> listSessions();

    SessionVO createSession(CreateSessionRequest request);

    SessionVO updateSession(Long id, UpdateSessionRequest request);

    void deleteSession(Long id);

    List<MessageVO> listMessages(Long sessionId);

    AttachmentVO uploadAttachment(MultipartFile file);

    SseEmitter stream(ChatStreamRequest request);
}
