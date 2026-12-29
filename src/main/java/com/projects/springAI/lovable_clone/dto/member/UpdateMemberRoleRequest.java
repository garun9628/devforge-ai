package com.projects.springAI.lovable_clone.dto.member;

import com.projects.springAI.lovable_clone.enums.ProjectRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(
        @NotNull ProjectRole role
) {
}
