package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.McpDeleteConfirmation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface McpDeleteConfirmationRepository extends JpaRepository<McpDeleteConfirmation, Long> {
    Optional<McpDeleteConfirmation> findByToken(String token);
}
