package com.example.hs.dto.request;

import lombok.Data;

import java.util.List;

@Data
public class UpdateSessionRequest {
    private String title;
    private String modelKey;
    private List<Long> datasetIds;
}
