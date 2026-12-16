package com.moujitx.homebox.server.entity;

import com.moujitx.homebox.server.enums.TripType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_templates")
@Getter
@Setter
@NoArgsConstructor
public class TicketTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 64)
    private String templateKey;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripType tripType;

    @Column(nullable = false)
    private boolean builtIn = false;

    @Column(nullable = false)
    private boolean isDefault = false;

    @Column(nullable = false)
    private Double aspectRatio = 1.5;

    @Column(length = 64)
    private String backgroundColor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "background_file_id")
    private FileRecord backgroundFile;

    @Column(columnDefinition = "LONGTEXT", nullable = false)
    private String layoutConfig;

    @Column(length = 255)
    private String description;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
