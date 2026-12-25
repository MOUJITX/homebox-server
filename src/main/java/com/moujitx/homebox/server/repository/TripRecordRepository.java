package com.moujitx.homebox.server.repository;

import com.moujitx.homebox.server.entity.TripRecord;
import com.moujitx.homebox.server.enums.TripType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TripRecordRepository extends JpaRepository<TripRecord, Long> {

    boolean existsByTemplateId(Long templateId);

    @Query("""
            SELECT t FROM TripRecord t
            LEFT JOIN FETCH t.template
            WHERE (:tripType IS NULL OR t.tripType = :tripType)
              AND (:passengerName IS NULL OR :passengerName = '' OR t.passengerName = :passengerName)
              AND (:startTime IS NULL OR t.departureTime >= :startTime)
              AND (:endTime IS NULL OR t.departureTime < :endTime)
              AND (:search IS NULL OR :search = ''
                   OR LOWER(t.departurePlace) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(t.arrivalPlace) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.departureCode, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.arrivalCode, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.carrierNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.carrierName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.passengerName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.ticketNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.remark, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<TripRecord> findWithFilters(
            @Param("search") String search,
            @Param("tripType") TripType tripType,
            @Param("passengerName") String passengerName,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            Pageable pageable);

    @Query("SELECT DISTINCT t.passengerName FROM TripRecord t WHERE t.passengerName IS NOT NULL AND t.passengerName <> '' ORDER BY t.passengerName")
    List<String> findDistinctPassengerNames();

    @Query("SELECT DISTINCT t.departurePlace, t.departureCode FROM TripRecord t WHERE (:tripType IS NULL OR t.tripType = :tripType) ORDER BY t.departurePlace")
    List<Object[]> findDistinctDeparturePlaces(@Param("tripType") TripType tripType);

    @Query("SELECT DISTINCT t.arrivalPlace, t.arrivalCode FROM TripRecord t WHERE (:tripType IS NULL OR t.tripType = :tripType) ORDER BY t.arrivalPlace")
    List<Object[]> findDistinctArrivalPlaces(@Param("tripType") TripType tripType);

    @Query("SELECT DISTINCT t.carrierName FROM TripRecord t WHERE (:tripType IS NULL OR t.tripType = :tripType) AND t.carrierName IS NOT NULL AND t.carrierName <> '' ORDER BY t.carrierName")
    List<String> findDistinctCarrierNames(@Param("tripType") TripType tripType);

    @Query("SELECT DISTINCT t.seatClass FROM TripRecord t WHERE (:tripType IS NULL OR t.tripType = :tripType) AND t.seatClass IS NOT NULL AND t.seatClass <> '' ORDER BY t.seatClass")
    List<String> findDistinctSeatClasses(@Param("tripType") TripType tripType);

    @Query("SELECT DISTINCT t.passengerName, t.passengerIdNo FROM TripRecord t WHERE t.passengerName IS NOT NULL AND t.passengerName <> '' ORDER BY t.passengerName")
    List<Object[]> findDistinctPassengers();

    @Query("SELECT t.extraData FROM TripRecord t WHERE t.tripType = com.moujitx.homebox.server.enums.TripType.TRAIN AND t.extraData IS NOT NULL AND t.extraData <> ''")
    List<String> findTrainExtraDataList();

    @Query("SELECT t.extraData FROM TripRecord t WHERE (:tripType IS NULL OR t.tripType = :tripType) AND t.extraData IS NOT NULL AND t.extraData <> ''")
    List<String> findExtraDataList(@Param("tripType") TripType tripType);

    @Query("""
            SELECT t.tripType, COUNT(t), COALESCE(SUM(t.price), 0) FROM TripRecord t
            WHERE (:tripType IS NULL OR t.tripType = :tripType)
              AND (:passengerName IS NULL OR :passengerName = '' OR t.passengerName = :passengerName)
              AND (:startTime IS NULL OR t.departureTime >= :startTime)
              AND (:endTime IS NULL OR t.departureTime < :endTime)
              AND (:search IS NULL OR :search = ''
                   OR LOWER(t.departurePlace) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(t.arrivalPlace) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.departureCode, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.arrivalCode, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.carrierNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.carrierName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.passengerName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.ticketNumber, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(t.remark, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            GROUP BY t.tripType
            """)
    List<Object[]> summarizeWithFilters(
            @Param("search") String search,
            @Param("tripType") TripType tripType,
            @Param("passengerName") String passengerName,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);
}
