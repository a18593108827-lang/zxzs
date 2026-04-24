package com.example.hs.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class AdminUpdateUserPlanRequest {
    @Min(0)
    @Max(3)
    private Integer planId;
}

