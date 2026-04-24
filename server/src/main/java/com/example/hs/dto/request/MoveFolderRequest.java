package com.example.hs.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MoveFolderRequest {

    @NotNull(message = "目标父级ID不能为空")
    @Min(value = 0, message = "父级ID不合法")
    private Long parentId;
}
