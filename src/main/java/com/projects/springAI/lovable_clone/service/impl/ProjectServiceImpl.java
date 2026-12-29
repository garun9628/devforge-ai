package com.projects.springAI.lovable_clone.service.impl;

import com.projects.springAI.lovable_clone.enums.ProjectRole;
import com.projects.springAI.lovable_clone.dto.project.ProjectRequest;
import com.projects.springAI.lovable_clone.dto.project.ProjectResponse;
import com.projects.springAI.lovable_clone.dto.project.ProjectSummaryResponse;
import com.projects.springAI.lovable_clone.entity.Project;
import com.projects.springAI.lovable_clone.entity.ProjectMember;
import com.projects.springAI.lovable_clone.entity.ProjectMemberId;
import com.projects.springAI.lovable_clone.entity.User;
import com.projects.springAI.lovable_clone.error.BadRequestException;
import com.projects.springAI.lovable_clone.error.ResourceNotFoundException;
import com.projects.springAI.lovable_clone.mapper.ProjectMapper;
import com.projects.springAI.lovable_clone.repository.ProjectMemberRepository;
import com.projects.springAI.lovable_clone.repository.ProjectRepository;
import com.projects.springAI.lovable_clone.repository.UserRepository;
import com.projects.springAI.lovable_clone.security.AuthUtil;
import com.projects.springAI.lovable_clone.service.ProjectService;
import com.projects.springAI.lovable_clone.service.ProjectTemplateService;
import com.projects.springAI.lovable_clone.service.SubscriptionService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE,  makeFinal = true)
@Transactional
public class ProjectServiceImpl implements ProjectService {
    ProjectRepository projectRepository;
    UserRepository userRepository;
    ProjectMapper projectMapper;
    ProjectMemberRepository projectMemberRepository;
    AuthUtil authUtil;
    SubscriptionService subscriptionService;
    ProjectTemplateService  projectTemplateService;

    @Override
    public List<ProjectSummaryResponse> getUserProjects() {
        Long userId = authUtil.getCurrentUserId();
        var projectWithRoles = projectRepository.findAllAccessibleByUser(userId);
        return projectWithRoles.stream()
                .map(p -> projectMapper.toProjectSummaryResponse(p.getProject(), p.getRole()))
                .toList();
    }

    @Override
    @PreAuthorize("@security.canViewProject(#projectId)")
    public ProjectSummaryResponse getUserProjectById(Long projectId) {
        Long userId = authUtil.getCurrentUserId();
        ProjectRepository.ProjectWithRole projectWithRole = projectRepository.findAccessibleProjectsByIdWithRole(projectId, userId)
                .orElseThrow(() -> new BadRequestException("Project with id " + projectId + " not found"));

        return projectMapper.toProjectSummaryResponse(projectWithRole.getProject(), projectWithRole.getRole());
    }

    @Override
    public ProjectResponse createProject(ProjectRequest request) {
        // Check current plan of the user before creating a project
        if(!subscriptionService.canCreateNewProject()) {
            throw new BadRequestException("User cannot create new project with current plan, Upgrade plan now.");
        }

        Long userId = authUtil.getCurrentUserId();

        // just want to store userId and not needed to populate fields,
        // then it's okay to get reference by id, it will create proxy and not making call to db
        User owner = userRepository.getReferenceById(userId);

        Project project = Project.builder()
                .name(request.name())
                .isPublic(false)
                .build();
        project = projectRepository.save(project);

        ProjectMemberId projectMemberId = new ProjectMemberId(project.getId(), owner.getId());
        ProjectMember projectMember = ProjectMember.builder()
                .id(projectMemberId)
                .projectRole(ProjectRole.OWNER)
                .user(owner)
                .acceptedAt(Instant.now())
                .invitedAt(Instant.now())
                .project(project)
                .build();

        projectMemberRepository.save(projectMember);

        projectTemplateService.initializeProjectFromTemplate(project.getId());

        return projectMapper.toProjectResponse(project);
    }

    @Override
    @PreAuthorize("@security.canEditProject(#projectId)")
    public ProjectResponse updateProject(Long projectId, ProjectRequest request) {
        Long userId = authUtil.getCurrentUserId();
        Project project = getAccessibleProjectsById(projectId, userId);

        project.setName(request.name());
        project = projectRepository.save(project);

        return projectMapper.toProjectResponse(projectRepository.save(project));
    }

    @Override
    @PreAuthorize("@security.canDeleteProject(#projectId)")
    public void softDelete(Long projectId) {
        Long userId = authUtil.getCurrentUserId();
        Project project = getAccessibleProjectsById(projectId, userId);
        project.setDeletedAt(Instant.now());
        projectRepository.save(project);
    }

    public Project getAccessibleProjectsById(Long projectId , Long userId) {
        return projectRepository.findAccessibleProjectsById(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId.toString()));
    }
}
