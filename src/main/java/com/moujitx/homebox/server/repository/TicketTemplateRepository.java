package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.TicketTemplate;
import com.moujitx.homebox.server.enums.TripType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketTemplateRepository extends JpaRepository<TicketTemplate, Long> {

    Optional<TicketTemplate> findByTemplateKey(String templateKey);

    boolean existsByTemplateKey(String templateKey);

    List<TicketTemplate> findAllByOrderByBuiltInDescIsDefaultDescIdAsc();

    List<TicketTemplate> findByTripTypeOrderByBuiltInDescIsDefaultDescIdAsc(TripType tripType);

    Optional<TicketTemplate> findFirstByTripTypeAndIsDefaultTrue(TripType tripType);

    Optional<TicketTemplate> findFirstByTripTypeOrderByBuiltInDescIdAsc(TripType tripType);
}
