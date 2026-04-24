package com.example.hs.dto.request;

import lombok.Data;

import java.util.List;

@Data
public class CreateSessionRequest {
    private String title;
    private String modelKey;
    private List<Long> datasetIds;
}
