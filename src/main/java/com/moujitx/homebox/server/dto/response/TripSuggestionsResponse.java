package com.moujitx.homebox.server.dto.response;

import java.util.List;
import java.util.Map;

public record TripSuggestionsResponse(
        List<PlaceSuggestion> places,
        List<PassengerSuggestion> passengers,
        List<String> carriers,
        List<String> checkings,
        List<String> seatClasses,
        Map<String, List<String>> extraFields
) {
    public record PlaceSuggestion(String name, String code) {
    }

    public record PassengerSuggestion(String name, String idNo) {
    }
}
