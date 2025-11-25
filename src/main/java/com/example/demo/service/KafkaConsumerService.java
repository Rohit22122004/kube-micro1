package com.example.demo.service;

import com.example.demo.dto.KubeEvent;
import com.example.demo.entity.PodEvent;
import com.example.demo.repo.PodEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class KafkaConsumerService {

    private final PodEventRepository podEventRepository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final WebSocketService webSocketService;

    public KafkaConsumerService(PodEventRepository podEventRepository,
                                RedisTemplate<String, Object> redisTemplate,
                                WebSocketService webSocketService) {
        this.podEventRepository = podEventRepository;
        this.redisTemplate = redisTemplate;
        this.webSocketService = webSocketService;
    }

    @KafkaListener(topics = "pod-events", groupId = "kubevision-consumer")
    public void consumePodEvent(KubeEvent event) {
        log.debug("Received pod event: {}", event);

        // Save to database
        PodEvent podEvent = new PodEvent();
        podEvent.setPodName(event.getPodName());
        podEvent.setEventType(event.getType());
        podEvent.setStatus(event.getStatus());
        podEvent.setNodeName(event.getNodeName());
        podEvent.setMessage(event.getMessage());
        podEvent.setTimestamp(event.getTimestamp());
        podEventRepository.save(podEvent);

        // Cache in Redis
        String key = "pod:" + event.getPodName();
        redisTemplate.opsForValue().set(key, event, 5, TimeUnit.MINUTES);

        // Push to recent events list
        redisTemplate.opsForList().leftPush("events:recent", event);
        redisTemplate.opsForList().trim("events:recent", 0, 99); // Keep last 100

        // Send to WebSocket clients
        webSocketService.sendEvent(event);
    }

    @KafkaListener(topics = "node-events", groupId = "kubevision-consumer")
    public void consumeNodeEvent(KubeEvent event) {
        log.debug("Received node event: {}", event);

        // Cache in Redis
        String key = "node:" + event.getNodeName();
        redisTemplate.opsForValue().set(key, event, 5, TimeUnit.MINUTES);

        // Push to recent events
        redisTemplate.opsForList().leftPush("events:recent", event);
        redisTemplate.opsForList().trim("events:recent", 0, 99);

        // Send to WebSocket
        webSocketService.sendEvent(event);
    }

    @KafkaListener(topics = "deployment-events", groupId = "kubevision-consumer")
    public void consumeDeploymentEvent(KubeEvent event) {
        log.debug("Received deployment event: {}", event);

        // Cache current deployment status
        String key = "deployment:" + event.getPodName();
        redisTemplate.opsForValue().set(key, event, 10, TimeUnit.MINUTES);

        // Send to WebSocket
        webSocketService.sendEvent(event);
    }

    @KafkaListener(topics = "pipeline-events", groupId = "kubevision-consumer")
    public void consumePipelineEvent(KubeEvent event) {
        log.debug("Received pipeline event: {}", event);

        // Cache pipeline stage status
        String key = "pipeline:" + event.getPodName() + ":" + event.getNodeName();
        redisTemplate.opsForValue().set(key, event, 30, TimeUnit.MINUTES);

        // Send to WebSocket
        webSocketService.sendEvent(event);
    }
}