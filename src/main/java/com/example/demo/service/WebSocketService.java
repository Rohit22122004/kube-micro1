package com.example.demo.service;

import com.example.demo.dto.KubeEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class WebSocketService {

    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void sendEvent(KubeEvent event) {
        try {
            messagingTemplate.convertAndSend("/topic/events", event);
            log.debug("Sent event via WebSocket: {}", event);
        } catch (Exception e) {
            log.error("Failed to send WebSocket message", e);
        }
    }
}
