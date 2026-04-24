package com.example.hs.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class MessageVO {
    private Long id;
    private Long sessionId;
    private String role;
    private String content;
    private List<AttachmentVO> attachments;
    private LocalDateTime createdAt;
}
