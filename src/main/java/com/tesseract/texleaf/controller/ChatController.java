package com.tesseract.texleaf.controller;

import com.tesseract.texleaf.constant.SuccessCodes;
import com.tesseract.texleaf.model.enums.ProjectRole;
import com.tesseract.texleaf.payload.common.ApiResponse;
import com.tesseract.texleaf.payload.common.ResponseBuilder;
import com.tesseract.texleaf.payload.response.ChatMessageResponse;
import com.tesseract.texleaf.service.AccessService;
import com.tesseract.texleaf.service.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/projects/{id}/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;
    private final AccessService access;

    @GetMapping
    public ResponseEntity<ApiResponse<List<ChatMessageResponse>>> history(@PathVariable Long id, Principal principal) {
        access.require(id, access.currentUser(principal), ProjectRole.VIEWER);
        return ResponseBuilder.ok(chatService.history(id), SuccessCodes.CHAT_FETCHED, "Chat history fetched");
    }
}
