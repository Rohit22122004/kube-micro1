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
@RequestMapping("/api/nodes")
public class NodeController {

    private final ProviderManager providerManager;

    public NodeController(ProviderManager providerManager) {
        this.providerManager = providerManager;
    }

    @GetMapping
    public ResponseEntity<List<NodeDTO>> getNodes() {
        List<NodeDTO> nodes = providerManager.getActiveProvider().getNodes();

        // Populate pods for each node
        for (NodeDTO node : nodes) {
            List<PodDTO> pods = providerManager.getActiveProvider().getPods(node.getName());
            node.setPods(pods);
        }

        return ResponseEntity.ok(nodes);
    }

    @GetMapping("/{nodeName}/pods")
    public ResponseEntity<List<PodDTO>> getNodePods(@PathVariable String nodeName) {
        List<PodDTO> pods = providerManager.getActiveProvider().getPods(nodeName);
        return ResponseEntity.ok(pods);
    }
}

