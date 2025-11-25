package com.example.demo.dto;
import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PipelineDTO {
    private String pipelineName;
    private String source;
    private String status;
    private List<PipelineStageDTO> stages;
    private LocalDateTime startTime;
}