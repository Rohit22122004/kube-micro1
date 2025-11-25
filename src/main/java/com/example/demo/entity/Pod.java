package com.example.demo.entity;
import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity
@Table(name = "pods")
@Data
public class Pod {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String namespace;
    private String nodeName;
    private String status;
    private String phase;
    private Integer restartCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
