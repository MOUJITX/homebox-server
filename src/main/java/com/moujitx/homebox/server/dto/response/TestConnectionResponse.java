package com.moujitx.homebox.server.dto.response;

public record TestConnectionResponse(
        boolean success,
        String message,
        Boolean visionSupported,
        String visionMessage
) {
    public TestConnectionResponse(boolean success, String message) {
        this(success, message, null, null);
    }
}
