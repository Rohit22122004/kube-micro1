package com.example.demo.service;

import com.example.demo.dto.KubeEvent;
import io.fabric8.kubernetes.api.model.Node;
import io.fabric8.kubernetes.api.model.Pod;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Slf4j
@Service
public class KafkaProducerService {

    private static final String POD_EVENTS_TOPIC = "pod-events";
    private static final String NODE_EVENTS_TOPIC = "node-events";
    private static final String DEPLOYMENT_EVENTS_TOPIC = "deployment-events";
    private static final String PIPELINE_EVENTS_TOPIC = "pipeline-events";

    private final KafkaTemplate<String, KubeEvent> kafkaTemplate;

    public KafkaProducerService(KafkaTemplate<String, KubeEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void sendPodEvent(String cluster, String action, Pod pod) {
        KubeEvent event = new KubeEvent();
        event.setCluster(cluster);
        event.setType("POD_" + action);
        event.setPodName(pod.getMetadata().getName());
        event.setStatus(pod.getStatus().getPhase());
        event.setNodeName(pod.getSpec().getNodeName());
        event.setTimestamp(LocalDateTime.now());
        event.setMessage("Pod " + action.toLowerCase());

        kafkaTemplate.send(POD_EVENTS_TOPIC, event);
        log.debug("Sent pod event: {}", event);
    }

    public void sendNodeEvent(String cluster, String action, Node node) {
        KubeEvent event = new KubeEvent();
        event.setCluster(cluster);
        event.setType("NODE_" + action);
        event.setNodeName(node.getMetadata().getName());
        event.setStatus(node.getStatus().getConditions().stream()
                .filter(c -> "Ready".equals(c.getType()))
                .findFirst()
                .map(c -> c.getStatus())
                .orElse("Unknown"));
        event.setTimestamp(LocalDateTime.now());
        event.setMessage("Node " + action.toLowerCase());

        kafkaTemplate.send(NODE_EVENTS_TOPIC, event);
        log.debug("Sent node event: {}", event);
    }

    public void sendDeploymentEvent(String cluster, String deploymentName, String status) {
        KubeEvent event = new KubeEvent();
        event.setCluster(cluster);
        event.setType("DEPLOYMENT_UPDATE");
        event.setPodName(deploymentName);
        event.setStatus(status);
        event.setTimestamp(LocalDateTime.now());
        event.setMessage("Deployment updated");

        kafkaTemplate.send(DEPLOYMENT_EVENTS_TOPIC, event);
        log.debug("Sent deployment event: {}", event);
    }

    public void sendPipelineEvent(String pipelineName, String stage, String status) {
        KubeEvent event = new KubeEvent();
        event.setCluster("pipeline");
        event.setType("PIPELINE_STAGE");
        event.setPodName(pipelineName);
        event.setStatus(status);
        event.setNodeName(stage);
        event.setTimestamp(LocalDateTime.now());
        event.setMessage("Pipeline stage " + stage + " " + status);

        kafkaTemplate.send(PIPELINE_EVENTS_TOPIC, event);
        log.debug("Sent pipeline event: {}", event);
    }
}