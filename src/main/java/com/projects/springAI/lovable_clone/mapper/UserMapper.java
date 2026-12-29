package com.projects.springAI.lovable_clone.mapper;

import com.projects.springAI.lovable_clone.dto.auth.SignupRequest;
import com.projects.springAI.lovable_clone.dto.auth.UserProfileResponse;
import com.projects.springAI.lovable_clone.entity.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {
    User toEntity(SignupRequest signupRequest);

    UserProfileResponse toUserProfileResponse(User user);
}
