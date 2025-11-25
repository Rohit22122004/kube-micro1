package com.example.demo.controller;

import com.example.demo.dto.*;
import com.example.demo.entity.User;
import com.example.demo.repo.UserRepository;
import com.example.demo.service.JwtService;
import com.example.demo.service.ProviderManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
@Slf4j
@RestController
@RequestMapping("/api/cluster")
public class ClusterController {

    private final ProviderManager providerManager;

    public ClusterController(ProviderManager providerManager) {
        this.providerManager = providerManager;
    }

    @PostMapping("/select")
    public ResponseEntity<String> selectCluster(@RequestBody ClusterSelectionRequest request) {
        log.info("Switching to provider: {}", request.getProvider());
        providerManager.switchProvider(request.getProvider());
        return ResponseEntity.ok("Switched to " + request.getProvider());
    }

    @GetMapping("/current")
    public ResponseEntity<String> getCurrentCluster() {
        return ResponseEntity.ok(providerManager.getActiveProviderName());
    }

    @GetMapping("/info")
    public ResponseEntity<String> getClusterInfo() {
        return ResponseEntity.ok(providerManager.getActiveProvider().getClusterInfo());
    }
}