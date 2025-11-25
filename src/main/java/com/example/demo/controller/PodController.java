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
@RequestMapping("/api/pods")
public class PodController {

    private final ProviderManager providerManager;

    public PodController(ProviderManager providerManager) {
        this.providerManager = providerManager;
    }

    @GetMapping("/{podName}/logs")
    public ResponseEntity<LogResponse> getPodLogs(
            @PathVariable String podName,
            @RequestParam(defaultValue = "default") String namespace) {

        String logs = providerManager.getActiveProvider().getPodLogs(podName, namespace);
        return ResponseEntity.ok(new LogResponse(podName, logs));
    }
}

