package com.example.demo.repo;
import com.example.demo.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface PodEventRepository extends JpaRepository<PodEvent, Long> {
    List<PodEvent> findTop100ByOrderByTimestampDesc();
    List<PodEvent> findByPodName(String podName);
}