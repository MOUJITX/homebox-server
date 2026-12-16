package com.moujitx.homebox.server.entity;

import com.moujitx.homebox.server.enums.TripType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "trip_records")
@Getter
@Setter
@NoArgsConstructor
public class TripRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripType tripType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id")
    private TicketTemplate template;

    @Column(nullable = false, length = 100)
    private String departurePlace;

    @Column(length = 64)
    private String departureCode;

    @Column(nullable = false, length = 100)
    private String arrivalPlace;

    @Column(length = 64)
    private String arrivalCode;

    @Column(nullable = false)
    private LocalDateTime departureTime;

    private LocalDateTime arrivalTime;

    @Column(length = 64)
    private String carrierNumber;

    @Column(length = 100)
    private String carrierName;

    @Column(length = 64)
    private String seatClass;

    @Column(length = 64)
    private String seatNumber;

    @Column(length = 100)
    private String passengerName;

    @Column(length = 64)
    private String passengerIdNo;

    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    @Column(length = 100)
    private String ticketNumber;

    @Column(columnDefinition = "TEXT")
    private String remark;

    @Column(columnDefinition = "TEXT")
    private String extraData;

    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 16)
    private List<TripPicture> pictures = new ArrayList<>();

    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 16)
    private List<TripAttachment> attachments = new ArrayList<>();

    @OneToMany(mappedBy = "trip", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 16)
    private List<TripInvoice> invoices = new ArrayList<>();

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
