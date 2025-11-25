package com.example.demo.entity;
import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Table(name = "pod_events")
@Data
public class PodEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String podName;
    private String eventType; // POD_ADDED, POD_UPDATED, POD_DELETED
    private String status;
    private String nodeName;
    private String message;
    private LocalDateTime timestamp;
}