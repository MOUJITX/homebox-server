package com.moujitx.homebox.server.controller;

import com.moujitx.homebox.server.dto.request.CreateTripRequest;
import com.moujitx.homebox.server.dto.request.UpdateTripRequest;
import com.moujitx.homebox.server.dto.response.*;
import com.moujitx.homebox.server.enums.TripType;
import com.moujitx.homebox.server.service.TripParseService;
import com.moujitx.homebox.server.service.TripService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trips")
@RequiredArgsConstructor
public class TripController {

    private final TripService tripService;
    private final TripParseService tripParseService;

    @PostMapping("/parse")
    public ResponseEntity<TripParseResponse> parseTripFile(@RequestParam("file") MultipartFile file) throws IOException {
        return ResponseEntity.ok(tripParseService.parseFile(file.getBytes(), file.getOriginalFilename()));
    }

    @PostMapping("/parse-text")
    public ResponseEntity<TripParseResponse> parseTripText(@RequestBody Map<String, String> body) {
        return ResponseEntity.ok(tripParseService.parseText(body.get("text")));
    }

    @PostMapping("/parse-invoice/{invoiceId}")
    public ResponseEntity<TripParseResponse> parseFromInvoice(@PathVariable Long invoiceId) {
        return ResponseEntity.ok(tripParseService.parseFromInvoice(invoiceId));
    }

    @GetMapping
    public ResponseEntity<Page<TripResponse>> getTrips(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) TripType tripType,
            @RequestParam(required = false) String passengerName,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "departureTime") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        Sort sort = sortDir.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);
        return ResponseEntity.ok(tripService.getTrips(search, tripType, passengerName, year, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TripDetailResponse> getTripById(@PathVariable Long id) {
        return ResponseEntity.ok(tripService.getTripById(id));
    }

    @PostMapping
    public ResponseEntity<TripDetailResponse> createTrip(@Valid @RequestBody CreateTripRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tripService.createTrip(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TripDetailResponse> updateTrip(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTripRequest request) {
        return ResponseEntity.ok(tripService.updateTrip(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTrip(@PathVariable Long id) {
        tripService.deleteTrip(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/summary")
    public ResponseEntity<TripSummaryResponse> getSummary(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) TripType tripType,
            @RequestParam(required = false) String passengerName,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(tripService.getSummary(search, tripType, passengerName, year));
    }

    @GetMapping("/suggestions")
    public ResponseEntity<TripSuggestionsResponse> getSuggestions(
            @RequestParam(required = false) TripType tripType) {
        return ResponseEntity.ok(tripService.getSuggestions(tripType));
    }

    @GetMapping("/passenger-names")
    public ResponseEntity<List<String>> getPassengerNames() {
        return ResponseEntity.ok(tripService.getPassengerNames());
    }

    @GetMapping("/{tripId}/invoices")
    public ResponseEntity<List<TripInvoiceResponse>> getTripInvoices(@PathVariable Long tripId) {
        return ResponseEntity.ok(tripService.getTripInvoices(tripId));
    }

    @PostMapping("/{tripId}/invoices/{invoiceId}")
    public ResponseEntity<Void> bindInvoice(@PathVariable Long tripId, @PathVariable Long invoiceId) {
        tripService.bindInvoice(tripId, invoiceId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{tripId}/invoices/{invoiceId}")
    public ResponseEntity<Void> unbindInvoice(@PathVariable Long tripId, @PathVariable Long invoiceId) {
        tripService.unbindInvoice(tripId, invoiceId);
        return ResponseEntity.noContent().build();
    }
}
