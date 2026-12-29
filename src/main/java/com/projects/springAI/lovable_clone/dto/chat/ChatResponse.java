package com.projects.springAI.lovable_clone.dto.chat;

import com.projects.springAI.lovable_clone.entity.ChatEvent;
import com.projects.springAI.lovable_clone.entity.ChatSession;
import com.projects.springAI.lovable_clone.enums.MessageRole;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.List;

public record ChatResponse(

        Long id,
        ChatSession chatSession,
        List<ChatEventResponse>events,
        String content,
        MessageRole role,
        Integer tokensUsed,
        Instant createdAt
) {
}
