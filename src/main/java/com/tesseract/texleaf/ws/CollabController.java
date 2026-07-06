package com.tesseract.texleaf.ws;

import com.tesseract.texleaf.model.entity.User;
import com.tesseract.texleaf.model.enums.ProjectRole;
import com.tesseract.texleaf.service.AccessService;
import com.tesseract.texleaf.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Real-time collaboration over STOMP.
 *
 * Clients subscribe to /topic/project/{id} and send to /app/project/{id}/...
 * Document sync is last-writer-wins with a server-assigned version per file;
 * edits are persisted to disk so autosave and collab share one code path.
 */
@Controller
@RequiredArgsConstructor
public class CollabController {

    private final SimpMessagingTemplate broker;
    private final AccessService access;
    private final FileService files;

    /** Server-side version counter per "projectId:path". */
    private final ConcurrentHashMap<String, AtomicLong> versions = new ConcurrentHashMap<>();

    public record EditMessage(String path, String content, String clientId) {}
    public record CursorMessage(String path, Integer line, Integer ch, String clientId) {}
    public record ChatMessage(String text) {}
    public record PresenceMessage(String status) {}

    @MessageMapping("/project/{id}/edit")
    public void edit(@DestinationVariable Long id, @Payload EditMessage msg, Principal principal) {
        User user = access.currentUser(principal);
        access.require(id, user, ProjectRole.EDITOR);
        files.write(id, msg.path(), msg.content());
        long version = versions
                .computeIfAbsent(id + ":" + msg.path(), k -> new AtomicLong())
                .incrementAndGet();
        broker.convertAndSend("/topic/project/" + id, Map.of(
                "type", "edit",
                "path", msg.path(),
                "content", msg.content(),
                "version", version,
                "clientId", msg.clientId() == null ? "" : msg.clientId(),
                "user", user.getUsername()));
    }

    @MessageMapping("/project/{id}/cursor")
    public void cursor(@DestinationVariable Long id, @Payload CursorMessage msg, Principal principal) {
        User user = access.currentUser(principal);
        access.require(id, user, ProjectRole.VIEWER);
        broker.convertAndSend("/topic/project/" + id, Map.of(
                "type", "cursor",
                "path", msg.path() == null ? "" : msg.path(),
                "line", msg.line() == null ? 0 : msg.line(),
                "ch", msg.ch() == null ? 0 : msg.ch(),
                "clientId", msg.clientId() == null ? "" : msg.clientId(),
                "user", user.getUsername()));
    }

    @MessageMapping("/project/{id}/chat")
    public void chat(@DestinationVariable Long id, @Payload ChatMessage msg, Principal principal) {
        User user = access.currentUser(principal);
        access.require(id, user, ProjectRole.VIEWER);
        if (msg.text() == null || msg.text().isBlank()) return;
        broker.convertAndSend("/topic/project/" + id, Map.of(
                "type", "chat",
                "user", user.getUsername(),
                "text", msg.text().strip(),
                "at", System.currentTimeMillis()));
    }

    @MessageMapping("/project/{id}/presence")
    public void presence(@DestinationVariable Long id, @Payload PresenceMessage msg, Principal principal) {
        User user = access.currentUser(principal);
        access.require(id, user, ProjectRole.VIEWER);
        broker.convertAndSend("/topic/project/" + id, Map.of(
                "type", "presence",
                "user", user.getUsername(),
                "status", "leave".equals(msg.status()) ? "leave" : "join"));
    }
}
