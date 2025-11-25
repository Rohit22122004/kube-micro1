package com.example.demo.repo;
import com.example.demo.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface PodRepository extends JpaRepository<Pod, Long> {
    List<Pod> findByNodeName(String nodeName);
    List<Pod> findByNamespace(String namespace);
    Optional<Pod> findByName(String name);
}