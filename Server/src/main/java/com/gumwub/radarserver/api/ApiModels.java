package com.gumwub.radarserver.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ApiModels {
    private ApiModels() {}

    public record LoginRequest(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Size(max = 128) String password) {}

    public record LoginResponse(String accessToken, String tokenType, long expiresIn) {}

    public record RadarResponse(String id, String name) {}

    public record RadarListResponse(List<RadarResponse> radars) {
        public RadarListResponse {
            radars = List.copyOf(radars);
        }
    }

    public record SettingsPayload(
            @NotNull @Min(0) @Max(100) Integer robotCoverage,
            @NotNull @Min(0) @Max(180) Integer motorSweepDegrees,
            @NotNull @Min(2) @Max(400) Integer sensitivityCm) {}

    public record ReadingResponse(double distanceCm, double angleDegrees, Instant scannedAt) {}

    public record StatusResponse(String status) {}

    public record ErrorResponse(String error, String message) {}
}
