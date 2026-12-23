package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.ApiKey;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

    @EntityGraph(attributePaths = {"user", "user.role"})
    Optional<ApiKey> findByKeyHash(String keyHash);

    @EntityGraph(attributePaths = {"user"})
    List<ApiKey> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"user"})
    List<ApiKey> findByUserIdOrderByCreatedAtDesc(Long userId);
}
