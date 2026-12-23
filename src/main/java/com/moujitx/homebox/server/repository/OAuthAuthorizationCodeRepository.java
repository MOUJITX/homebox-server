package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.OAuthAuthorizationCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OAuthAuthorizationCodeRepository extends JpaRepository<OAuthAuthorizationCode, Long> {
    Optional<OAuthAuthorizationCode> findByCode(String code);
}
