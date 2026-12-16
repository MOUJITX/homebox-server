package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.TripPicture;
import jakarta.persistence.Tuple;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TripPictureRepository extends JpaRepository<TripPicture, Long> {

    List<TripPicture> findByTripId(Long tripId);

    boolean existsByTripIdAndFileId(Long tripId, Long fileId);

    void deleteByTripIdAndFileId(Long tripId, Long fileId);

    @Query("SELECT p.trip.id, COUNT(p) FROM TripPicture p WHERE p.trip.id IN :tripIds GROUP BY p.trip.id")
    List<Tuple> countByTripIds(@Param("tripIds") List<Long> tripIds);
}
