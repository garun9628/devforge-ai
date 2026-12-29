package com.projects.springAI.lovable_clone.service;

import com.projects.springAI.lovable_clone.dto.auth.UserProfileResponse;

public interface UserService {
    UserProfileResponse getProfile(Long userId);
}
