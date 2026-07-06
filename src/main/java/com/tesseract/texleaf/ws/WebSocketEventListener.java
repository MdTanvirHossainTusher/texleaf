package com.tesseract.texleaf.ws;

import com.tesseract.texleaf.service.PresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Map;

/**
 * Removes a user from presence when their WebSocket actually closes and rebroadcasts
 * the room roster — this is what makes presence self-correct on tab close / disconnect.
 */
@Component
@RequiredArgsConstructor
public class WebSocketEventListener {

    private final PresenceService presence;
    private final SimpMessagingTemplate broker;

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        String sessionId = StompHeaderAccessor.wrap(event.getMessage()).getSessionId();
        Long projectId = presence.leave(sessionId);
        if (projectId != null) {
            broker.convertAndSend("/topic/project/" + projectId, Map.of(
                    "type", "presence",
                    "users", presence.roster(projectId)));
        }
    }
}
