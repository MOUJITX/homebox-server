package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.OAuthToken;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OAuthTokenRepository extends JpaRepository<OAuthToken, Long> {

    @EntityGraph(attributePaths = {"user", "user.role"})
    Optional<OAuthToken> findByAccessTokenHash(String accessTokenHash);

    @EntityGraph(attributePaths = {"user", "user.role"})
    Optional<OAuthToken> findByRefreshTokenHash(String refreshTokenHash);

    @EntityGraph(attributePaths = {"user"})
    List<OAuthToken> findAllByOrderByCreatedAtDesc();
}
