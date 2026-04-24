package com.example.hs.dto.request;

import com.example.hs.dto.response.AttachmentVO;
import lombok.Data;

import java.util.List;

@Data
public class ChatStreamRequest {
    private Long sessionId;
    private String modelKey;
    private List<Long> datasetIds;
    private String content;
    private List<AttachmentVO> attachments;
}
