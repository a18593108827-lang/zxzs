package com.example.hs.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LoginResponse {
    private String token;
    private String tokenName;
    private Long userId;
    private String username;
    private String role;
}
