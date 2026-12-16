package com.moujitx.homebox.server.dto.response;

import java.util.List;

public record TripSuggestionsResponse(
        List<PlaceSuggestion> places,
        List<PassengerSuggestion> passengers,
        List<String> carriers,
        List<String> checkings
) {
    public record PlaceSuggestion(String name, String code) {
    }

    public record PassengerSuggestion(String name, String idNo) {
    }
}
