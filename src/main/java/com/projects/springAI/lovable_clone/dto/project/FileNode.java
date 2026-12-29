package com.projects.springAI.lovable_clone.dto.project;

import org.jspecify.annotations.NonNull;

public record FileNode(
        String path
) {
    @Override
    public String toString() {
        return path;
    }
}
