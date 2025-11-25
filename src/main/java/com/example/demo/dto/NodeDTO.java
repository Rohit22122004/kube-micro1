package com.example.demo.dto;
import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class NodeDTO {
    private String name;
    private String status;
    private String cpu;
    private String memory;
    private List<PodDTO> pods;
}
