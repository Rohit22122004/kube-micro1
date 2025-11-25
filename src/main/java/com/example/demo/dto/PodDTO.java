package com.example.demo.dto;
import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PodDTO {
    private String name;
    private String namespace;
    private String status;
    private String phase;
    private String nodeName;
    private Integer restartCount;
    private LocalDateTime createdAt;
}