package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.request.CreateTripRequest;
import com.moujitx.homebox.server.dto.request.UpdateTripRequest;
import com.moujitx.homebox.server.dto.response.*;
import com.moujitx.homebox.server.entity.Invoice;
import com.moujitx.homebox.server.entity.TripInvoice;
import com.moujitx.homebox.server.entity.TripRecord;
import com.moujitx.homebox.server.enums.TripType;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.*;
import com.moujitx.homebox.server.util.StringUtil;
import jakarta.persistence.Tuple;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TripService {

    private final TripRecordRepository tripRepository;
    private final TicketTemplateService templateService;
    private final TripPictureRepository pictureRepository;
    private final TripPictureService tripPictureService;
    private final TripAttachmentRepository attachmentRepository;
    private final TripInvoiceRepository tripInvoiceRepository;
    private final InvoiceRepository invoiceRepository;
    private final tools.jackson.databind.ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public TripSummaryResponse getSummary(
            String search,
            TripType tripType,
            String passengerName,
            Integer year) {
        String searchParam = StringUtil.normalizeSearch(search);
        LocalDateTime startTime = year != null ? LocalDateTime.of(year, 1, 1, 0, 0) : null;
        LocalDateTime endTime = year != null ? LocalDateTime.of(year + 1, 1, 1, 0, 0) : null;

        long trainCount = 0;
        long flightCount = 0;
        long otherCount = 0;
        java.math.BigDecimal totalPrice = java.math.BigDecimal.ZERO;

        for (Object[] row : tripRepository.summarizeWithFilters(searchParam, tripType, passengerName, startTime, endTime)) {
            TripType type = (TripType) row[0];
            long cnt = ((Number) row[1]).longValue();
            java.math.BigDecimal sum = row[2] instanceof java.math.BigDecimal bd
                    ? bd
                    : new java.math.BigDecimal(String.valueOf(row[2]));
            if (type == TripType.TRAIN) trainCount = cnt;
            else if (type == TripType.FLIGHT) flightCount = cnt;
            else otherCount = cnt;
            totalPrice = totalPrice.add(sum);
        }
        return new TripSummaryResponse(trainCount + flightCount + otherCount, trainCount, flightCount, otherCount, totalPrice);
    }

    @Transactional(readOnly = true)
    public Page<TripResponse> getTrips(
            String search,
            TripType tripType,
            String passengerName,
            Integer year,
            Pageable pageable) {
        String searchParam = StringUtil.normalizeSearch(search);
        LocalDateTime startTime = year != null ? LocalDateTime.of(year, 1, 1, 0, 0) : null;
        LocalDateTime endTime = year != null ? LocalDateTime.of(year + 1, 1, 1, 0, 0) : null;

        Page<TripRecord> page = tripRepository.findWithFilters(
                searchParam, tripType, passengerName, startTime, endTime, pageable);

        if (page.isEmpty()) {
            return page.map(t -> TripResponse.from(t, 0, 0, 0));
        }

        List<Long> tripIds = page.getContent().stream().map(TripRecord::getId).toList();
        Map<Long, Long> pictureCounts = toCountMap(pictureRepository.countByTripIds(tripIds));
        Map<Long, Long> attachmentCounts = toCountMap(attachmentRepository.countByTripIds(tripIds));
        Map<Long, Long> invoiceCounts = toCountMap(tripInvoiceRepository.countByTripIds(tripIds));

        return page.map(t -> TripResponse.from(
                t,
                pictureCounts.getOrDefault(t.getId(), 0L),
                attachmentCounts.getOrDefault(t.getId(), 0L),
                invoiceCounts.getOrDefault(t.getId(), 0L)
        ));
    }

    @Transactional(readOnly = true)
    public TripDetailResponse getTripById(Long id) {
        TripRecord trip = findOrThrow(id);
        return buildDetailResponse(trip);
    }

    @Transactional
    public TripDetailResponse createTrip(CreateTripRequest request) {
        TripRecord trip = new TripRecord();
        trip.setTripType(request.getTripType());
        trip.setTemplate(templateService.resolveTemplate(request.getTemplateId(), request.getTripType()));
        trip.setDeparturePlace(request.getDeparturePlace().trim());
        trip.setDepartureCode(trimOrNull(request.getDepartureCode()));
        trip.setArrivalPlace(request.getArrivalPlace().trim());
        trip.setArrivalCode(trimOrNull(request.getArrivalCode()));
        trip.setDepartureTime(request.getDepartureTime());
        trip.setArrivalTime(request.getArrivalTime());
        trip.setCarrierNumber(trimOrNull(request.getCarrierNumber()));
        trip.setCarrierName(trimOrNull(request.getCarrierName()));
        trip.setSeatClass(trimOrNull(request.getSeatClass()));
        trip.setSeatNumber(trimOrNull(request.getSeatNumber()));
        trip.setPassengerName(trimOrNull(request.getPassengerName()));
        trip.setPassengerIdNo(trimOrNull(request.getPassengerIdNo()));
        trip.setPrice(request.getPrice());
        trip.setTicketNumber(trimOrNull(request.getTicketNumber()));
        trip.setRemark(trimOrNull(request.getRemark()));
        trip.setExtraData(request.getExtraData());

        TripRecord saved = tripRepository.save(trip);

        if (request.getInvoiceId() != null) {
            bindInvoice(saved.getId(), request.getInvoiceId());
        }

        if (request.getPictureFileIds() != null && !request.getPictureFileIds().isEmpty()) {
            for (Long fileId : new java.util.LinkedHashSet<>(request.getPictureFileIds())) {
                if (fileId != null) {
                    tripPictureService.link(saved.getId(), fileId);
                }
            }
        }

        return buildDetailResponse(saved);
    }

    @Transactional
    public TripDetailResponse updateTrip(Long id, UpdateTripRequest request) {
        TripRecord trip = findOrThrow(id);

        if (request.getTripType() != null) {
            trip.setTripType(request.getTripType());
        }
        if (request.getTemplateId() != null) {
            trip.setTemplate(templateService.resolveTemplate(request.getTemplateId(), trip.getTripType()));
        }
        if (request.getDeparturePlace() != null && !request.getDeparturePlace().isBlank()) {
            trip.setDeparturePlace(request.getDeparturePlace().trim());
        }
        if (request.getDepartureCode() != null) {
            trip.setDepartureCode(trimOrNull(request.getDepartureCode()));
        }
        if (request.getArrivalPlace() != null && !request.getArrivalPlace().isBlank()) {
            trip.setArrivalPlace(request.getArrivalPlace().trim());
        }
        if (request.getArrivalCode() != null) {
            trip.setArrivalCode(trimOrNull(request.getArrivalCode()));
        }
        if (request.getDepartureTime() != null) {
            trip.setDepartureTime(request.getDepartureTime());
        }
        if (request.getArrivalTime() != null) {
            trip.setArrivalTime(request.getArrivalTime());
        }
        if (request.getCarrierNumber() != null) {
            trip.setCarrierNumber(trimOrNull(request.getCarrierNumber()));
        }
        if (request.getCarrierName() != null) {
            trip.setCarrierName(trimOrNull(request.getCarrierName()));
        }
        if (request.getSeatClass() != null) {
            trip.setSeatClass(trimOrNull(request.getSeatClass()));
        }
        if (request.getSeatNumber() != null) {
            trip.setSeatNumber(trimOrNull(request.getSeatNumber()));
        }
        if (request.getPassengerName() != null) {
            trip.setPassengerName(trimOrNull(request.getPassengerName()));
        }
        if (request.getPassengerIdNo() != null) {
            trip.setPassengerIdNo(trimOrNull(request.getPassengerIdNo()));
        }
        if (request.getPrice() != null) {
            trip.setPrice(request.getPrice());
        }
        if (request.getTicketNumber() != null) {
            trip.setTicketNumber(trimOrNull(request.getTicketNumber()));
        }
        if (request.getRemark() != null) {
            trip.setRemark(trimOrNull(request.getRemark()));
        }
        if (request.getExtraData() != null) {
            trip.setExtraData(request.getExtraData());
        }

        return buildDetailResponse(tripRepository.save(trip));
    }

    @Transactional
    public void deleteTrip(Long id) {
        TripRecord trip = findOrThrow(id);
        tripRepository.delete(trip);
    }

    @Transactional(readOnly = true)
    public TripSuggestionsResponse getSuggestions(TripType tripType) {
        Map<String, String> placeMap = new LinkedHashMap<>();
        for (Object[] row : tripRepository.findDistinctDeparturePlaces(tripType)) {
            addPlace(placeMap, (String) row[0], (String) row[1]);
        }
        for (Object[] row : tripRepository.findDistinctArrivalPlaces(tripType)) {
            addPlace(placeMap, (String) row[0], (String) row[1]);
        }
        List<TripSuggestionsResponse.PlaceSuggestion> places = placeMap.entrySet().stream()
                .map(e -> new TripSuggestionsResponse.PlaceSuggestion(e.getKey(), e.getValue()))
                .toList();

        Map<String, String> passengerMap = new LinkedHashMap<>();
        for (Object[] row : tripRepository.findDistinctPassengers()) {
            String name = (String) row[0];
            String idNo = (String) row[1];
            if (name != null && !name.isBlank()) {
                passengerMap.merge(name, idNo != null ? idNo : "", (oldVal, newVal) ->
                        oldVal.isBlank() ? newVal : oldVal);
            }
        }
        List<TripSuggestionsResponse.PassengerSuggestion> passengers = passengerMap.entrySet().stream()
                .map(e -> new TripSuggestionsResponse.PassengerSuggestion(e.getKey(), e.getValue().isBlank() ? null : e.getValue()))
                .toList();

        List<String> carriers = tripRepository.findDistinctCarrierNames(tripType);
        List<String> seatClasses = tripRepository.findDistinctSeatClasses(tripType);

        Set<String> checkingSet = new LinkedHashSet<>();
        for (String extraJson : tripRepository.findTrainExtraDataList()) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = objectMapper.readValue(extraJson, Map.class);
                Object checking = map.get("checking");
                if (checking != null && !String.valueOf(checking).isBlank()) {
                    checkingSet.add(String.valueOf(checking).trim());
                }
            } catch (Exception ignored) {
            }
        }

        Map<String, Set<String>> extraFieldSets = new LinkedHashMap<>();
        for (String extraJson : tripRepository.findExtraDataList(tripType)) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = objectMapper.readValue(extraJson, Map.class);
                for (Map.Entry<String, Object> entry : map.entrySet()) {
                    String k = entry.getKey();
                    Object v = entry.getValue();
                    if (k == null || k.isBlank() || v == null) {
                        continue;
                    }
                    if (v instanceof String || v instanceof Number || v instanceof Boolean) {
                        String str = String.valueOf(v).trim();
                        if (!str.isBlank()) {
                            extraFieldSets.computeIfAbsent(k, ignored -> new LinkedHashSet<>()).add(str);
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        Map<String, List<String>> extraFields = new LinkedHashMap<>();
        extraFieldSets.forEach((k, v) -> extraFields.put(k, new ArrayList<>(v)));

        return new TripSuggestionsResponse(places, passengers, carriers, new ArrayList<>(checkingSet), seatClasses, extraFields);
    }

    @Transactional(readOnly = true)
    public List<String> getPassengerNames() {
        return tripRepository.findDistinctPassengerNames();
    }

    @Transactional(readOnly = true)
    public List<TripInvoiceResponse> getTripInvoices(Long tripId) {
        if (!tripRepository.existsById(tripId)) {
            throw new ResourceNotFoundException("Trip record not found with id: " + tripId);
        }
        return tripInvoiceRepository.findByTripId(tripId).stream()
                .map(TripInvoiceResponse::from)
                .toList();
    }

    @Transactional
    public void bindInvoice(Long tripId, Long invoiceId) {
        TripRecord trip = findOrThrow(tripId);
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));
        if (tripInvoiceRepository.existsByTripIdAndInvoiceId(tripId, invoiceId)) {
            return;
        }
        TripInvoice binding = new TripInvoice();
        binding.setTrip(trip);
        binding.setInvoice(invoice);
        tripInvoiceRepository.save(binding);
    }

    @Transactional
    public void unbindInvoice(Long tripId, Long invoiceId) {
        if (!tripRepository.existsById(tripId)) {
            throw new ResourceNotFoundException("Trip record not found with id: " + tripId);
        }
        tripInvoiceRepository.deleteByTripIdAndInvoiceId(tripId, invoiceId);
    }

    private TripDetailResponse buildDetailResponse(TripRecord trip) {
        List<TripPictureResponse> pictures = pictureRepository.findByTripId(trip.getId()).stream()
                .map(TripPictureResponse::from)
                .toList();
        List<TripAttachmentResponse> attachments = attachmentRepository.findByTripId(trip.getId()).stream()
                .map(TripAttachmentResponse::from)
                .toList();
        List<TripInvoiceResponse> invoices = tripInvoiceRepository.findByTripId(trip.getId()).stream()
                .map(TripInvoiceResponse::from)
                .toList();
        return TripDetailResponse.from(trip, pictures, attachments, invoices);
    }

    private TripRecord findOrThrow(Long id) {
        return tripRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Trip record not found with id: " + id));
    }

    private static void addPlace(Map<String, String> map, String name, String code) {
        if (name == null || name.isBlank()) {
            return;
        }
        String normalizedCode = code != null ? code.trim() : "";
        map.merge(name.trim(), normalizedCode, (oldVal, newVal) -> oldVal.isBlank() ? newVal : oldVal);
    }

    private static Map<Long, Long> toCountMap(List<Tuple> tuples) {
        Map<Long, Long> map = new HashMap<>();
        for (Tuple t : tuples) {
            map.put((Long) t.get(0), (Long) t.get(1));
        }
        return map;
    }

    private static String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
