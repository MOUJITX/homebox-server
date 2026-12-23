package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.CreateTripRequest;
import com.moujitx.homebox.server.dto.request.UpdateTripRequest;
import com.moujitx.homebox.server.dto.response.TripDetailResponse;
import com.moujitx.homebox.server.entity.TicketTemplate;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.enums.TripType;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.TicketTemplateRepository;
import com.moujitx.homebox.server.service.TripService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.*;

@Component
@RequiredArgsConstructor
public class TripMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private final TripService tripService;
    private final TicketTemplateRepository ticketTemplateRepository;
    private final ObjectMapper objectMapper;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_trips",
                        "Lists trip records (trains, flights, other) with optional search, tripType, passengerName, and year filters.",
                        "trips",
                        "READ",
                        Set.of(McpScope.TRIPS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .string("search", "Search keyword (station, airport, train/flight number, ticket number, remark)")
                                .stringEnum("tripType", "Filter by trip type", List.of("TRAIN", "FLIGHT", "OTHER"), false)
                                .string("passengerName", "Filter by passenger name")
                                .integer("year", "Filter by departure year (e.g. 2026)")
                                .integer("page", "Zero-based page index (default 0)")
                                .integer("size", "Page size (default 20, max 50)")
                                .build(),
                        (ctx, args) -> {
                            String search = McpArgs.str(args, "search");
                            TripType tripType = parseTripType(McpArgs.str(args, "tripType"));
                            String passenger = McpArgs.str(args, "passengerName");
                            Integer year = McpArgs.intVal(args, "year", null);
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(50, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            return McpToolResult.of(tripService.getTrips(
                                    search, tripType, passenger, year,
                                    PageRequest.of(page, size, Sort.by("departureTime").descending())
                            ));
                        }
                ),
                new McpToolDefinition(
                        "get_trip_detail",
                        "Gets full details of a trip record including extra ticket fields, linked invoices, attachments, and pictures.",
                        "trips",
                        "READ",
                        Set.of(McpScope.TRIPS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Trip record ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            return McpToolResult.of(tripService.getTripById(id), String.valueOf(id), null, null);
                        }
                ),
                new McpToolDefinition(
                        "create_trip",
                        "Creates a new trip record (TRAIN, FLIGHT, or OTHER). Supports templateId or templateName auto-matching and optional invoiceId linkage.",
                        "trips",
                        "CREATE",
                        Set.of(McpScope.TRIPS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringEnum("tripType", "Trip type", List.of("TRAIN", "FLIGHT", "OTHER"), true)
                                .stringRequired("departurePlace", "Departure station / airport / city")
                                .string("departureCode", "Departure station pinyin or airport IATA code")
                                .stringRequired("arrivalPlace", "Arrival station / airport / city")
                                .string("arrivalCode", "Arrival station pinyin or airport IATA code")
                                .stringRequired("departureTime", "Departure time in ISO-8601 format (e.g. 2026-05-01T08:30:00)")
                                .string("arrivalTime", "Arrival time in ISO-8601 format")
                                .string("carrierNumber", "Train number (e.g. G123) or flight number (e.g. CA1501)")
                                .string("carrierName", "Carrier / airline / railway bureau name")
                                .string("seatClass", "Seat / cabin class (e.g. 二等座, 经济舱)")
                                .string("seatNumber", "Seat number (e.g. 05车08A号, 22A)")
                                .string("passengerName", "Passenger name")
                                .string("passengerIdNo", "Passenger ID number (masked or full)")
                                .number("price", "Ticket price")
                                .string("ticketNumber", "Ticket number")
                                .string("remark", "Remarks")
                                .integer("templateId", "Ticket template ID (optional)")
                                .string("templateName", "Ticket template name for automatic lookup if templateId omitted")
                                .integer("invoiceId", "Optional linked invoice ID")
                                .objectProp("extraData", "Extra ticket JSON object (e.g. gate, terminal, carNumber, orderNo, barcode)")
                                .build(),
                        (ctx, args) -> {
                            CreateTripRequest req = new CreateTripRequest();
                            TripType tripType = parseTripType(McpArgs.strRequired(args, "tripType"));
                            req.setTripType(tripType);
                            req.setTemplateId(resolveTemplateId(args, tripType));
                            req.setDeparturePlace(McpArgs.strRequired(args, "departurePlace"));
                            req.setDepartureCode(McpArgs.str(args, "departureCode"));
                            req.setArrivalPlace(McpArgs.strRequired(args, "arrivalPlace"));
                            req.setArrivalCode(McpArgs.str(args, "arrivalCode"));
                            req.setDepartureTime(McpArgs.dateTime(args, "departureTime"));
                            if (req.getDepartureTime() == null) {
                                throw new IllegalArgumentException("departureTime is required");
                            }
                            req.setArrivalTime(McpArgs.dateTime(args, "arrivalTime"));
                            req.setCarrierNumber(McpArgs.str(args, "carrierNumber"));
                            req.setCarrierName(McpArgs.str(args, "carrierName"));
                            req.setSeatClass(McpArgs.str(args, "seatClass"));
                            req.setSeatNumber(McpArgs.str(args, "seatNumber"));
                            req.setPassengerName(McpArgs.str(args, "passengerName"));
                            req.setPassengerIdNo(McpArgs.str(args, "passengerIdNo"));
                            req.setPrice(McpArgs.decimal(args, "price"));
                            req.setTicketNumber(McpArgs.str(args, "ticketNumber"));
                            req.setRemark(McpArgs.str(args, "remark"));
                            req.setInvoiceId(McpArgs.longVal(args, "invoiceId"));
                            req.setExtraData(extractExtraJson(args));

                            TripDetailResponse created = tripService.createTrip(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_trip",
                        "Updates an existing trip record by ID. Only provided fields will be updated.",
                        "trips",
                        "UPDATE",
                        Set.of(McpScope.TRIPS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Trip record ID")
                                .stringEnum("tripType", "Trip type", List.of("TRAIN", "FLIGHT", "OTHER"), false)
                                .string("departurePlace", "Departure place")
                                .string("departureCode", "Departure code")
                                .string("arrivalPlace", "Arrival place")
                                .string("arrivalCode", "Arrival code")
                                .string("departureTime", "Departure time (ISO-8601)")
                                .string("arrivalTime", "Arrival time (ISO-8601)")
                                .string("carrierNumber", "Train / flight number")
                                .string("carrierName", "Carrier name")
                                .string("seatClass", "Seat / cabin class")
                                .string("seatNumber", "Seat number")
                                .string("passengerName", "Passenger name")
                                .string("passengerIdNo", "Passenger ID number")
                                .number("price", "Ticket price")
                                .string("ticketNumber", "Ticket number")
                                .string("remark", "Remarks")
                                .integer("templateId", "Ticket template ID")
                                .objectProp("extraData", "Extra ticket JSON object")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            TripDetailResponse before = tripService.getTripById(id);

                            UpdateTripRequest req = new UpdateTripRequest();
                            if (McpArgs.str(args, "tripType") != null) {
                                req.setTripType(parseTripType(McpArgs.str(args, "tripType")));
                            }
                            req.setTemplateId(McpArgs.longVal(args, "templateId"));
                            req.setDeparturePlace(McpArgs.str(args, "departurePlace"));
                            req.setDepartureCode(McpArgs.str(args, "departureCode"));
                            req.setArrivalPlace(McpArgs.str(args, "arrivalPlace"));
                            req.setArrivalCode(McpArgs.str(args, "arrivalCode"));
                            req.setDepartureTime(McpArgs.dateTime(args, "departureTime"));
                            req.setArrivalTime(McpArgs.dateTime(args, "arrivalTime"));
                            req.setCarrierNumber(McpArgs.str(args, "carrierNumber"));
                            req.setCarrierName(McpArgs.str(args, "carrierName"));
                            req.setSeatClass(McpArgs.str(args, "seatClass"));
                            req.setSeatNumber(McpArgs.str(args, "seatNumber"));
                            req.setPassengerName(McpArgs.str(args, "passengerName"));
                            req.setPassengerIdNo(McpArgs.str(args, "passengerIdNo"));
                            req.setPrice(McpArgs.decimal(args, "price"));
                            req.setTicketNumber(McpArgs.str(args, "ticketNumber"));
                            req.setRemark(McpArgs.str(args, "remark"));
                            req.setExtraData(extractExtraJson(args));

                            TripDetailResponse after = tripService.updateTrip(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                )
        );
    }

    private TripType parseTripType(String value) {
        if (value == null) return null;
        try {
            return TripType.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid tripType: " + value + " (expected TRAIN, FLIGHT, OTHER)");
        }
    }

    private Long resolveTemplateId(JsonNode args, TripType tripType) {
        Long explicit = McpArgs.longVal(args, "templateId");
        if (explicit != null) return explicit;
        String templateName = McpArgs.str(args, "templateName");
        if (templateName != null) {
            return ticketTemplateRepository.findAll().stream()
                    .filter(t -> t.getName() != null && t.getName().equalsIgnoreCase(templateName))
                    .map(TicketTemplate::getId)
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }

    private String extractExtraJson(JsonNode args) {
        if (args == null || !args.has("extraData") || args.get("extraData").isNull()) return null;
        JsonNode node = args.get("extraData");
        return node.isString() ? node.asString() : objectMapper.writeValueAsString(node);
    }

    @Override
    public String module() {
        return "trip";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.TRIPS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        TripDetailResponse trip = tripService.getTripById(id);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("tripType", trip.getTripType());
        details.put("route", trip.getDeparturePlace() + " -> " + trip.getArrivalPlace());
        details.put("departureTime", trip.getDepartureTime());
        details.put("carrierNumber", trip.getCarrierNumber());
        details.put("passengerName", trip.getPassengerName());
        details.put("price", trip.getPrice());
        List<String> warnings = new ArrayList<>();
        if (trip.getAttachments() != null && !trip.getAttachments().isEmpty()) {
            warnings.add("Will also permanently delete " + trip.getAttachments().size() + " attachment(s).");
        }
        if (trip.getPictures() != null && !trip.getPictures().isEmpty()) {
            warnings.add("Will also permanently delete " + trip.getPictures().size() + " picture(s).");
        }
        String title = (trip.getCarrierNumber() != null ? trip.getCarrierNumber() + " " : "")
                + trip.getDeparturePlace() + " -> " + trip.getArrivalPlace();
        return McpDeletePreview.allowed(title, details, warnings);
    }

    @Override
    public Object captureSnapshot(Long id) {
        return tripService.getTripById(id);
    }

    @Override
    public void executeDelete(Long id) {
        tripService.deleteTrip(id);
    }
}
