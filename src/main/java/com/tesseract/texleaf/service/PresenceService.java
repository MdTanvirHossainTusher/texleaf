package com.tesseract.texleaf.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authoritative, server-side presence for project rooms.
 *
 * Keyed by STOMP session id so a real socket disconnect (tab close, crash, network drop)
 * removes the user reliably — no client "leave" message or timeout guessing required.
 * The same user in two tabs counts once in the roster (distinct usernames).
 */
@Service
public class PresenceService {

    /** projectId -> (sessionId -> username) */
    private final Map<Long, Map<String, String>> byProject = new ConcurrentHashMap<>();

    public void join(Long projectId, String sessionId, String username) {
        byProject.computeIfAbsent(projectId, k -> new ConcurrentHashMap<>()).put(sessionId, username);
    }

    /** Removes a session from whatever project it was in; returns that projectId, or null. */
    public Long leave(String sessionId) {
        for (Map.Entry<Long, Map<String, String>> entry : byProject.entrySet()) {
            if (entry.getValue().remove(sessionId) != null) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** Distinct usernames currently connected to the project, sorted. */
    public List<String> roster(Long projectId) {
        Map<String, String> sessions = byProject.get(projectId);
        if (sessions == null) return List.of();
        return sessions.values().stream().distinct().sorted().toList();
    }
}
