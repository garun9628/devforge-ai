package com.projects.springAI.lovable_clone.service;

import com.projects.springAI.lovable_clone.dto.auth.AuthResponse;
import com.projects.springAI.lovable_clone.dto.auth.LoginRequest;
import com.projects.springAI.lovable_clone.dto.auth.SignupRequest;

public interface AuthService {
    AuthResponse signup(SignupRequest request);

    AuthResponse login(LoginRequest request);
}
