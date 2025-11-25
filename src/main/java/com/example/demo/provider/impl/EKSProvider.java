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
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.eks.EksClient;
import software.amazon.awssdk.services.eks.model.Cluster;
import software.amazon.awssdk.services.eks.model.DescribeClusterRequest;
import software.amazon.awssdk.services.eks.model.DescribeClusterResponse;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.GetCallerIdentityRequest;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
public class EKSProvider implements KubernetesProvider {

    @Value("${kubevision.providers.eks.region:us-east-1}")
    private String region;

    @Value("${kubevision.providers.eks.cluster-name:kubevision}")
    private String clusterName;

    @Value("${kubevision.providers.eks.grafana-url:https://grafana.eks.company.com}")
    private String grafanaUrl;

    private KubernetesClient client;
    private Watch podWatch;
    private Watch nodeWatch;
    private final KafkaProducerService kafkaProducer;

    public EKSProvider(KafkaProducerService kafkaProducer) {
        this.kafkaProducer = kafkaProducer;
    }

    @Override
    public String getProviderName() {
        return "EKS";
    }

    @Override
    public void connect() {
        try {
            // Auto-detect AWS credentials
            DefaultCredentialsProvider credentialsProvider = DefaultCredentialsProvider.create();

            // Verify credentials
            try (StsClient stsClient = StsClient.builder()
                    .region(Region.of(region))
                    .credentialsProvider(credentialsProvider)
                    .build()) {

                stsClient.getCallerIdentity(GetCallerIdentityRequest.builder().build());
                log.info("AWS credentials validated successfully");
            }

            // Get EKS cluster information
            try (EksClient eksClient = EksClient.builder()
                    .region(Region.of(region))
                    .credentialsProvider(credentialsProvider)
                    .build()) {

                DescribeClusterResponse response = eksClient.describeCluster(
                        DescribeClusterRequest.builder()
                                .name(clusterName)
                                .build()
                );

                Cluster cluster = response.cluster();
                String endpoint = cluster.endpoint();
                String certificateAuthority = cluster.certificateAuthority().data();

                // Generate EKS token
                String token = generateEKSToken();

                // Build Kubernetes config
                Config config = new ConfigBuilder()
                        .withMasterUrl(endpoint)
                        .withCaCertData(certificateAuthority)
                        .withOauthToken(token)
                        .build();

                client = new KubernetesClientBuilder().withConfig(config).build();
                log.info("Connected to EKS cluster: {}", clusterName);
            }

        } catch (Exception e) {
            log.error("Failed to connect to EKS cluster", e);

            // Fallback to kubeconfig
            try {
                log.info("Attempting to connect using kubeconfig");
                String kubeconfigPath = System.getProperty("user.home") + "/.kube/config";

                if (Files.exists(Paths.get(kubeconfigPath))) {
                    Config config = Config.fromKubeconfig(
                            new String(Files.readAllBytes(Paths.get(kubeconfigPath)))
                    );
                    client = new KubernetesClientBuilder().withConfig(config).build();
                    log.info("Connected to EKS using kubeconfig");
                } else {
                    throw new RuntimeException("No valid authentication method found for EKS");
                }
            } catch (Exception fallbackError) {
                log.error("Fallback connection failed", fallbackError);
                throw new RuntimeException("Failed to connect to EKS cluster", fallbackError);
            }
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
        return String.format("EKS Cluster: %s (%s)", clusterName, region);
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

        log.info("Started watching EKS cluster events");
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

    /**
     * Generate EKS authentication token
     * This is a simplified version - in production, use AWS SDK's token generator
     */
    private String generateEKSToken() {
        try {
            // Use AWS CLI to get token (simplified approach)
            // In production, implement proper token generation using AWS SDK
            ProcessBuilder pb = new ProcessBuilder(
                    "aws", "eks", "get-token",
                    "--cluster-name", clusterName,
                    "--region", region
            );

            Process process = pb.start();
            String output = new String(process.getInputStream().readAllBytes());
            process.waitFor();

            // Parse token from output (simplified)
            // In production, properly parse the JSON response
            return output.trim();

        } catch (Exception e) {
            log.error("Failed to generate EKS token", e);
            return "";
        }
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