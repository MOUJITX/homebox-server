package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.TripInvoice;
import jakarta.persistence.Tuple;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TripInvoiceRepository extends JpaRepository<TripInvoice, Long> {

    List<TripInvoice> findByTripId(Long tripId);

    List<TripInvoice> findByInvoiceId(Long invoiceId);

    List<TripInvoice> findByInvoiceIdIn(List<Long> invoiceIds);

    boolean existsByTripIdAndInvoiceId(Long tripId, Long invoiceId);

    Optional<TripInvoice> findByTripIdAndInvoiceId(Long tripId, Long invoiceId);

    void deleteByTripIdAndInvoiceId(Long tripId, Long invoiceId);

    @Query("SELECT ti.trip.id, COUNT(ti) FROM TripInvoice ti WHERE ti.trip.id IN :tripIds GROUP BY ti.trip.id")
    List<Tuple> countByTripIds(@Param("tripIds") List<Long> tripIds);
}
