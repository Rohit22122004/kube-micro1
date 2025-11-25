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
@RequestMapping("/api/grafana")
public class GrafanaController {

    private final ProviderManager providerManager;

    public GrafanaController(ProviderManager providerManager) {
        this.providerManager = providerManager;
    }

    @GetMapping("/url")
    public ResponseEntity<String> getGrafanaUrl() {
        return ResponseEntity.ok(providerManager.getActiveProvider().getGrafanaUrl());
    }
}