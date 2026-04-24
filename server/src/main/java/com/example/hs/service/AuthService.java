package com.example.hs.service;

import com.example.hs.dto.request.LoginRequest;
import com.example.hs.dto.request.RegisterRequest;
import com.example.hs.dto.response.LoginResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);

    LoginResponse register(RegisterRequest request);

    void logout();

    LoginResponse currentUser();
}
