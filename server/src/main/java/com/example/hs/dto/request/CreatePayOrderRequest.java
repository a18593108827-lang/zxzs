package com.example.hs.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class CreatePayOrderRequest {

    @NotNull
    @Min(1)
    @Max(3)
    private Integer planId;

    @NotBlank
    @Pattern(regexp = "(?i)(ALIPAY|WECHAT)")
    private String channel;
}
