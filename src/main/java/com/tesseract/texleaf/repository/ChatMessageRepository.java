package com.tesseract.texleaf.repository;

import com.tesseract.texleaf.model.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    /** Most recent messages first; the service reverses them for chronological display. */
    List<ChatMessage> findTop200ByProjectIdOrderByIdDesc(Long projectId);
}
