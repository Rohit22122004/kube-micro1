package com.example.demo.dto;
import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class KubeEvent {
    private String cluster;
    private String type; // POD_ADDED, POD_UPDATED, POD_DELETED, NODE_UPDATE
    private String podName;
    private String status;
    private String nodeName;
    private LocalDateTime timestamp;
    private String message;
}