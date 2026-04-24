package com.example.hs.dto.response;

import lombok.Data;

@Data
public class AttachmentVO {
    private String objectKey;
    private String filename;
    private String mime;
    private Long size;
    private String url;
}
