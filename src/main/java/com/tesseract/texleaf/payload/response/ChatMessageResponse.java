package com.tesseract.texleaf.payload.response;

import com.tesseract.texleaf.model.entity.ChatMessage;

public record ChatMessageResponse(Long id, String user, String text, long at) {
    public static ChatMessageResponse from(ChatMessage m) {
        return new ChatMessageResponse(m.getId(), m.getUsername(), m.getText(), m.getCreatedAt().toEpochMilli());
    }
}
