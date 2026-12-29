package com.projects.springAI.lovable_clone.dto.chat;

import com.projects.springAI.lovable_clone.entity.ChatMessage;
import com.projects.springAI.lovable_clone.enums.ChatEventType;
import jakarta.persistence.*;

public record ChatEventResponse(
        Long id,
        ChatEventType type,
        Integer sequenceOrder,
        String content,
        String filePath,
        String metadata
) {
}
