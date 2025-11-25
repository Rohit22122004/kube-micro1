package com.example.demo.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.example.demo.dto.PipelineDTO;
import com.example.demo.dto.PipelineStageDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class PipelineService {

    @Value("${kubevision.cicd.jenkins.url:}")
    private String jenkinsUrl;

    @Value("${kubevision.cicd.jenkins.username:}")
    private String jenkinsUsername;

    @Value("${kubevision.cicd.jenkins.token:}")
    private String jenkinsToken;

    @Value("${kubevision.cicd.github.token:}")
    private String githubToken;

    private final WebClient webClient;
    private final ObjectMapper yamlMapper;
    private final KafkaProducerService kafkaProducer;

    public PipelineService(KafkaProducerService kafkaProducer) {
        this.webClient = WebClient.builder().build();
        this.yamlMapper = new ObjectMapper(new YAMLFactory());
        this.kafkaProducer = kafkaProducer;
    }

    /**
     * Parse GitHub Actions workflow YAML
     */
    public PipelineDTO parseGitHubActionsYaml(String yamlPath) {
        try {
            String content = new String(Files.readAllBytes(Paths.get(yamlPath)));
            Map<String, Object> workflow = yamlMapper.readValue(content, Map.class);

            PipelineDTO pipeline = new PipelineDTO();
            pipeline.setPipelineName((String) workflow.get("name"));
            pipeline.setSource("GITHUB_ACTIONS");
            pipeline.setStartTime(LocalDateTime.now());
            pipeline.setStatus("RUNNING");

            List<PipelineStageDTO> stages = new ArrayList<>();
            Map<String, Object> jobs = (Map<String, Object>) workflow.get("jobs");

            if (jobs != null) {
                int order = 0;
                for (Map.Entry<String, Object> entry : jobs.entrySet()) {
                    Map<String, Object> job = (Map<String, Object>) entry.getValue();
                    List<Map<String, Object>> steps = (List<Map<String, Object>>) job.get("steps");

                    if (steps != null) {
                        for (Map<String, Object> step : steps) {
                            PipelineStageDTO stage = new PipelineStageDTO();
                            stage.setStageName((String) step.getOrDefault("name", "Step " + order));
                            stage.setOrder(order++);
                            stage.setStatus("PENDING");
                            stages.add(stage);
                        }
                    }
                }
            }

            pipeline.setStages(stages);
            return pipeline;

        } catch (Exception e) {
            log.error("Failed to parse GitHub Actions YAML", e);
            return null;
        }
    }

    /**
     * Parse Jenkinsfile
     */
    public PipelineDTO parseJenkinsfile(String jenkinsfilePath) {
        try {
            String content = new String(Files.readAllBytes(Paths.get(jenkinsfilePath)));

            PipelineDTO pipeline = new PipelineDTO();
            pipeline.setPipelineName("Jenkins Pipeline");
            pipeline.setSource("JENKINS");
            pipeline.setStartTime(LocalDateTime.now());
            pipeline.setStatus("RUNNING");

            List<PipelineStageDTO> stages = new ArrayList<>();

            // Simple regex-based parsing for stage blocks
            String[] lines = content.split("\n");
            int order = 0;

            for (String line : lines) {
                line = line.trim();
                if (line.startsWith("stage(") || line.startsWith("stage (")) {
                    String stageName = extractStageName(line);

                    PipelineStageDTO stage = new PipelineStageDTO();
                    stage.setStageName(stageName);
                    stage.setOrder(order++);
                    stage.setStatus("PENDING");
                    stages.add(stage);
                }
            }

            pipeline.setStages(stages);
            return pipeline;

        } catch (Exception e) {
            log.error("Failed to parse Jenkinsfile", e);
            return null;
        }
    }

    /**
     * Fetch Jenkins build status
     */
    public PipelineDTO fetchJenkinsBuildStatus(String jobName, int buildNumber) {
        try {
            String url = String.format("%s/job/%s/%d/api/json",
                    jenkinsUrl, jobName, buildNumber);

            String response = webClient.get()
                    .uri(url)
                    .headers(headers -> headers.setBasicAuth(jenkinsUsername, jenkinsToken))
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            // Parse response and create pipeline DTO
            // This is a simplified version
            PipelineDTO pipeline = new PipelineDTO();
            pipeline.setPipelineName(jobName);
            pipeline.setSource("JENKINS");
            pipeline.setStatus("RUNNING");
            pipeline.setStartTime(LocalDateTime.now());

            return pipeline;

        } catch (Exception e) {
            log.error("Failed to fetch Jenkins build status", e);
            return null;
        }
    }

    /**
     * Fetch GitHub Actions workflow run
     */
    public PipelineDTO fetchGitHubActionsRun(String owner, String repo, long runId) {
        try {
            String url = String.format(
                    "https://api.github.com/repos/%s/%s/actions/runs/%d",
                    owner, repo, runId
            );

            String response = webClient.get()
                    .uri(url)
                    .headers(headers -> headers.setBearerAuth(githubToken))
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            // Parse GitHub Actions response
            Map<String, Object> run = new ObjectMapper().readValue(response, Map.class);

            PipelineDTO pipeline = new PipelineDTO();
            pipeline.setPipelineName((String) run.get("name"));
            pipeline.setSource("GITHUB_ACTIONS");
            pipeline.setStatus((String) run.get("status"));
            pipeline.setStartTime(LocalDateTime.now());

            return pipeline;

        } catch (Exception e) {
            log.error("Failed to fetch GitHub Actions run", e);
            return null;
        }
    }

    /**
     * Send pipeline event to Kafka
     */
    public void sendPipelineStageEvent(String pipelineName, String stageName, String status) {
        kafkaProducer.sendPipelineEvent(pipelineName, stageName, status);
    }

    /**
     * Monitor pipeline execution (simplified)
     */
    public void monitorPipeline(PipelineDTO pipeline) {
        // Simulate pipeline execution
        pipeline.getStages().forEach(stage -> {
            try {
                Thread.sleep(2000); // Simulate stage execution

                // Randomly determine success/failure
                String status = Math.random() > 0.1 ? "SUCCESS" : "FAILED";
                stage.setStatus(status);

                sendPipelineStageEvent(
                        pipeline.getPipelineName(),
                        stage.getStageName(),
                        status
                );

                if ("FAILED".equals(status)) {
                    stage.setErrorMessage("Build failed at this stage");
                    pipeline.setStatus("FAILED");
                    return;
                }

            } catch (InterruptedException e) {
                log.error("Pipeline monitoring interrupted", e);
            }
        });

        if (!"FAILED".equals(pipeline.getStatus())) {
            pipeline.setStatus("SUCCESS");
        }
    }

    private String extractStageName(String line) {
        // Extract stage name from: stage('Build') or stage("Build")
        int start = line.indexOf('\'');
        if (start == -1) start = line.indexOf('"');
        if (start == -1) return "Unknown Stage";

        int end = line.indexOf('\'', start + 1);
        if (end == -1) end = line.indexOf('"', start + 1);
        if (end == -1) return "Unknown Stage";

        return line.substring(start + 1, end);
    }
}
