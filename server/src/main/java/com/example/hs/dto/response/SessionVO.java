package com.example.hs.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class SessionVO {
    private Long id;
    private String title;
    private String modelKey;
    private List<Long> datasetIds;
    private LocalDateTime createdAt;
}
