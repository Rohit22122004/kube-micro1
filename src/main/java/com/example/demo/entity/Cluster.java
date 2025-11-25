package com.example.demo.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

// ===== Cluster Entity =====
@Entity
@Table(name = "clusters")
@Data
public class Cluster {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String provider; // KIND, MINIKUBE, EKS
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}