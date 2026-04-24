package com.example.hs.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class AdminUpdateUserStatusRequest {
    @Min(0)
    @Max(1)
    private Integer status;
}

