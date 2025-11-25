package com.example.demo.service;

import com.example.demo.provider.KubernetesProvider;
import com.example.demo.provider.impl.KindProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
public class ProviderManager {

    private final Map<String, KubernetesProvider> providers = new HashMap<>();
    private KubernetesProvider activeProvider;
    private final RedisTemplate<String, Object> redisTemplate;

    public ProviderManager(KindProvider kindProvider,
                           RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;

        // Register all providers
        providers.put("KIND", kindProvider);
        // Add Minikube and EKS providers when implemented
        // providers.put("MINIKUBE", minikubeProvider);
        // providers.put("EKS", eksProvider);

        // Set default provider
        switchProvider("KIND");
    }

    public synchronized void switchProvider(String providerName) {
        if (!providers.containsKey(providerName)) {
            throw new IllegalArgumentException("Provider not found: " + providerName);
        }

        // Stop current provider
        if (activeProvider != null) {
            log.info("Stopping current provider: {}", activeProvider.getProviderName());
            activeProvider.stopWatching();
            activeProvider.disconnect();
        }

        // Clear Redis cache
        clearCache();

        // Switch to new provider
        activeProvider = providers.get(providerName);
        log.info("Switching to provider: {}", providerName);

        // Connect and start watching
        activeProvider.connect();
        activeProvider.startWatching();

        log.info("Provider switched successfully to: {}", providerName);
    }

    public KubernetesProvider getActiveProvider() {
        if (activeProvider == null) {
            throw new IllegalStateException("No active provider");
        }
        return activeProvider;
    }

    public String getActiveProviderName() {
        return activeProvider != null ? activeProvider.getProviderName() : "NONE";
    }

    private void clearCache() {
        try {
            redisTemplate.delete("pods:*");
            redisTemplate.delete("nodes:*");
            redisTemplate.delete("events:*");
            log.info("Redis cache cleared");
        } catch (Exception e) {
            log.error("Failed to clear Redis cache", e);
        }
    }
}