package com.projects.springAI.lovable_clone.repository;

import com.projects.springAI.lovable_clone.entity.ChatSession;
import com.projects.springAI.lovable_clone.entity.ChatSessionId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatSessionRepository extends JpaRepository<ChatSession, ChatSessionId> {
}
