package com.example.demo.provider.impl;

import com.example.demo.dto.NodeDTO;
import com.example.demo.dto.PodDTO;
import com.example.demo.provider.KubernetesProvider;
import com.example.demo.service.KafkaProducerService;
import io.fabric8.kubernetes.api.model.Node;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.client.Config;
import io.fabric8.kubernetes.client.ConfigBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import io.fabric8.kubernetes.client.Watch;
import io.fabric8.kubernetes.client.Watcher;
import io.fabric8.kubernetes.client.WatcherException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
public class MinikubeProvider implements KubernetesProvider {

    @Value("${kubevision.providers.minikube.kubeconfig:~/.kube/config}")
    private String kubeconfigPath;

    @Value("${kubevision.providers.minikube.grafana-url:http://localhost:3000}")
    private String grafanaUrl;

    private KubernetesClient client;
    private Watch podWatch;
    private Watch nodeWatch;
    private final KafkaProducerService kafkaProducer;

    public MinikubeProvider(KafkaProducerService kafkaProducer) {
        this.kafkaProducer = kafkaProducer;
    }

    @Override
    public String getProviderName() {
        return "MINIKUBE";
    }

    @Override
    public void connect() {
        try {
            // Read kubeconfig file contents
            String kubeConfigContents = Files.readString(Paths.get(kubeconfigPath));

            // Build config using Fabric8 supported method
            Config config = Config.fromKubeconfig(kubeConfigContents);

            // Create Kubernetes client
            client = new KubernetesClientBuilder().withConfig(config).build();

            log.info("Connected to Minikube cluster");
        } catch (Exception e) {
            log.error("Failed to connect to Minikube cluster", e);
            throw new RuntimeException("Failed to connect to Minikube cluster", e);
        }
    }


    @Override
    public void disconnect() {
        stopWatching();
        if (client != null) {
            client.close();
        }
    }

    @Override
    public KubernetesClient getClient() {
        return client;
    }

    @Override
    public String getClusterInfo() {
        return client.getMasterUrl().toString();
    }

    @Override
    public List<NodeDTO> getNodes() {
        return client.nodes().list().getItems().stream()
                .map(this::convertToNodeDTO)
                .collect(Collectors.toList());
    }

    @Override
    public List<PodDTO> getPods(String nodeName) {
        return client.pods().inAnyNamespace().list().getItems().stream()
                .filter(pod -> nodeName.equals(pod.getSpec().getNodeName()))
                .map(this::convertToPodDTO)
                .collect(Collectors.toList());
    }

    @Override
    public String getPodLogs(String podName, String namespace) {
        return client.pods().inNamespace(namespace).withName(podName).getLog();
    }

    @Override
    public void startWatching() {
        // Watch pods
        podWatch = client.pods().inAnyNamespace().watch(new Watcher<Pod>() {
            @Override
            public void eventReceived(Action action, Pod pod) {
                kafkaProducer.sendPodEvent(getProviderName(), action.name(), pod);
            }

            @Override
            public void onClose(WatcherException e) {
                if (e != null) {
                    log.error("Pod watcher closed with error", e);
                }
            }
        });

        // Watch nodes
        nodeWatch = client.nodes().watch(new Watcher<Node>() {
            @Override
            public void eventReceived(Action action, Node node) {
                kafkaProducer.sendNodeEvent(getProviderName(), action.name(), node);
            }

            @Override
            public void onClose(WatcherException e) {
                if (e != null) {
                    log.error("Node watcher closed with error", e);
                }
            }
        });

        log.info("Started watching Minikube cluster events");
    }

    @Override
    public void stopWatching() {
        if (podWatch != null) {
            podWatch.close();
        }
        if (nodeWatch != null) {
            nodeWatch.close();
        }
    }

    @Override
    public String getGrafanaUrl() {
        return grafanaUrl;
    }

    private NodeDTO convertToNodeDTO(Node node) {
        NodeDTO dto = new NodeDTO();
        dto.setName(node.getMetadata().getName());
        dto.setStatus(node.getStatus().getConditions().stream()
                .filter(c -> "Ready".equals(c.getType()))
                .findFirst()
                .map(c -> c.getStatus())
                .orElse("Unknown"));
        dto.setCpu(node.getStatus().getCapacity().get("cpu").getAmount());
        dto.setMemory(node.getStatus().getCapacity().get("memory").getAmount());
        return dto;
    }

    private PodDTO convertToPodDTO(Pod pod) {
        PodDTO dto = new PodDTO();
        dto.setName(pod.getMetadata().getName());
        dto.setNamespace(pod.getMetadata().getNamespace());
        dto.setStatus(pod.getStatus().getPhase());
        dto.setPhase(pod.getStatus().getPhase());
        dto.setNodeName(pod.getSpec().getNodeName());
        dto.setRestartCount(pod.getStatus().getContainerStatuses() != null ?
                pod.getStatus().getContainerStatuses().stream()
                        .mapToInt(cs -> cs.getRestartCount())
                        .sum() : 0);
        return dto;
    }
}