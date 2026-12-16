package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.TripAttachment;
import jakarta.persistence.Tuple;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TripAttachmentRepository extends JpaRepository<TripAttachment, Long> {

    List<TripAttachment> findByTripId(Long tripId);

    boolean existsByTripIdAndFileId(Long tripId, Long fileId);

    void deleteByTripIdAndFileId(Long tripId, Long fileId);

    @Query("SELECT a.trip.id, COUNT(a) FROM TripAttachment a WHERE a.trip.id IN :tripIds GROUP BY a.trip.id")
    List<Tuple> countByTripIds(@Param("tripIds") List<Long> tripIds);
}
