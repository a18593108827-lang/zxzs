package com.example.hs.dto.response;

import lombok.Data;

@Data
public class DatasetPickVO {
    private Long id;
    private String name;
    private String description;
    private Long folderId;
    private String folderName;
    private Long fileCount;
}
