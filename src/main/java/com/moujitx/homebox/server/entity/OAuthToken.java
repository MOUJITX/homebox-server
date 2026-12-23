package com.moujitx.homebox.server.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "oauth_tokens", indexes = {
        @Index(name = "idx_oauth_access_hash", columnList = "accessTokenHash", unique = true),
        @Index(name = "idx_oauth_refresh_hash", columnList = "refreshTokenHash", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
public class OAuthToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 128)
    private String clientId;

    @Column(nullable = false, length = 200)
    private String clientName;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 64)
    private String accessTokenHash;

    @Column(nullable = false, unique = true, length = 64)
    private String refreshTokenHash;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String scopesJson;

    @Column(nullable = false)
    private LocalDateTime accessExpiresAt;

    @Column(nullable = false)
    private LocalDateTime refreshExpiresAt;

    private LocalDateTime lastUsedAt;

    @Column(nullable = false)
    private boolean revoked = false;

    @Setter(AccessLevel.NONE)
    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;
}
