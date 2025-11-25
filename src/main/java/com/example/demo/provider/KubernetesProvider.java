package com.example.demo.provider;

import com.example.demo.dto.NodeDTO;
import com.example.demo.dto.PodDTO;
import io.fabric8.kubernetes.api.model.Node;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.client.KubernetesClient;

import java.util.List;

public interface KubernetesProvider {

    /**
     * Get provider name
     */
    String getProviderName();

    /**
     * Initialize and connect to cluster
     */
    void connect();

    /**
     * Disconnect from cluster
     */
    void disconnect();

    /**
     * Get Kubernetes client
     */
    KubernetesClient getClient();

    /**
     * Get cluster information
     */
    String getClusterInfo();

    /**
     * Get all nodes
     */
    List<NodeDTO> getNodes();

    /**
     * Get pods for a specific node
     */
    List<PodDTO> getPods(String nodeName);

    /**
     * Get pod logs
     */
    String getPodLogs(String podName, String namespace);

    /**
     * Start watching Kubernetes events
     */
    void startWatching();

    /**
     * Stop watching events
     */
    void stopWatching();

    /**
     * Get Grafana URL for this provider
     */
    String getGrafanaUrl();
}