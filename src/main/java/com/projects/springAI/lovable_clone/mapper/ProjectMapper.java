package com.projects.springAI.lovable_clone.mapper;

import com.projects.springAI.lovable_clone.dto.project.ProjectResponse;
import com.projects.springAI.lovable_clone.dto.project.ProjectSummaryResponse;
import com.projects.springAI.lovable_clone.entity.Project;
import com.projects.springAI.lovable_clone.enums.ProjectRole;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ProjectMapper {

    ProjectResponse toProjectResponse(Project project);

//    @Mapping(target = "projectName", source = "name")
    ProjectSummaryResponse toProjectSummaryResponse(Project project, ProjectRole role);

    List<ProjectSummaryResponse> toListOfProjectSummaryResponse(List<Project> projects);
}
