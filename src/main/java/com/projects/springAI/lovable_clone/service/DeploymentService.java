package com.projects.springAI.lovable_clone.service;

import com.projects.springAI.lovable_clone.dto.deployment.DeployResponse;

public interface DeploymentService {

    DeployResponse deploy(Long projectId);
}
