package com.example.demo.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Table(name = "nodes")
@Data
public class Node {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String clusterId;
    private String status;
    private String cpu;
    private String memory;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}