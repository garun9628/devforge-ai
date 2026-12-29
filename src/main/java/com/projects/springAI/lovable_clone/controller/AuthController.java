package com.projects.springAI.lovable_clone.controller;

import com.projects.springAI.lovable_clone.dto.auth.AuthResponse;
import com.projects.springAI.lovable_clone.dto.auth.LoginRequest;
import com.projects.springAI.lovable_clone.dto.auth.SignupRequest;
import com.projects.springAI.lovable_clone.dto.auth.UserProfileResponse;
import com.projects.springAI.lovable_clone.security.AuthUtil;
import com.projects.springAI.lovable_clone.service.AuthService;
import com.projects.springAI.lovable_clone.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final UserService userService;
    private final AuthUtil authUtil;

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@RequestBody SignupRequest request) {
        return ResponseEntity.ok(authService.signup(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getCurrentUser() {
        Long userId = authUtil.getCurrentUserId();
        return ResponseEntity.ok(userService.getProfile(userId));
    }

}
