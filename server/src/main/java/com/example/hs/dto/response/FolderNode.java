package com.example.hs.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class FolderNode {
    private Long id;
    private String name;
    private Long parentId;
    private Integer sort;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<FolderNode> children = new ArrayList<>();
}
