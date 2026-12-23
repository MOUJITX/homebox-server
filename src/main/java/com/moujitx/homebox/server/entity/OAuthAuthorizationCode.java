package com.moujitx.homebox.server.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "oauth_authorization_codes", indexes = {
        @Index(name = "idx_oauth_code", columnList = "code", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
public class OAuthAuthorizationCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 128)
    private String code;

    @Column(nullable = false, length = 128)
    private String clientId;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false, length = 1000)
    private String redirectUri;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String scopesJson;

    @Column(nullable = false, length = 256)
    private String codeChallenge;

    @Column(nullable = false, length = 16)
    private String codeChallengeMethod;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private boolean used = false;

    @Setter(AccessLevel.NONE)
    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;
}
