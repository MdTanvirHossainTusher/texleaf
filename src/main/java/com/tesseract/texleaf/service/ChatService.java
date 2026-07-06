package com.tesseract.texleaf.service;

import com.tesseract.texleaf.model.entity.ChatMessage;
import com.tesseract.texleaf.model.entity.User;
import com.tesseract.texleaf.payload.response.ChatMessageResponse;
import com.tesseract.texleaf.repository.ChatMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatMessageRepository repo;

    @Transactional
    public ChatMessageResponse save(Long projectId, User user, String text) {
        String trimmed = text.strip();
        if (trimmed.length() > ChatMessage.MAX_TEXT) {
            trimmed = trimmed.substring(0, ChatMessage.MAX_TEXT);
        }
        ChatMessage message = new ChatMessage();
        message.setProjectId(projectId);
        message.setUserId(user.getId());
        message.setUsername(user.getUsername());
        message.setText(trimmed);
        repo.save(message);
        return ChatMessageResponse.from(message);
    }

    @Transactional(readOnly = true)
    public List<ChatMessageResponse> history(Long projectId) {
        List<ChatMessage> latest = new ArrayList<>(repo.findTop200ByProjectIdOrderByIdDesc(projectId));
        Collections.reverse(latest); // oldest -> newest for display
        return latest.stream().map(ChatMessageResponse::from).toList();
    }
}
