package com.gumwub.radarserver.radar;

import com.gumwub.radarserver.api.ApiModels;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class RadarController {
    private final RadarService radarService;
    private final JdbcTemplate jdbc;

    public RadarController(RadarService radarService, JdbcTemplate jdbc) {
        this.radarService = radarService;
        this.jdbc = jdbc;
    }

    @GetMapping("/status")
    public ApiModels.StatusResponse status() {
        jdbc.queryForObject("SELECT 1", Integer.class);
        return new ApiModels.StatusResponse("UP");
    }

    @GetMapping("/radars")
    public ApiModels.RadarListResponse radars(@AuthenticationPrincipal Jwt jwt) {
        return new ApiModels.RadarListResponse(radarService.listOwned(userId(jwt)));
    }

    @GetMapping("/radars/available-to-claim")
    public ApiModels.RadarListResponse availableToClaim() {
        return new ApiModels.RadarListResponse(radarService.listAvailableToClaim());
    }

    @PutMapping("/radars/{radarId}/claim")
    public ApiModels.RadarResponse claim(
            @PathVariable long radarId, @AuthenticationPrincipal Jwt jwt) {
        return radarService.claim(radarId, userId(jwt));
    }

    @GetMapping("/radars/{radarId}/reading")
    public ApiModels.ReadingResponse reading(
            @PathVariable long radarId, @AuthenticationPrincipal Jwt jwt) {
        return radarService.getLatestReading(radarId, userId(jwt));
    }

    @GetMapping("/radars/{radarId}/settings")
    public ApiModels.SettingsPayload settings(
            @PathVariable long radarId, @AuthenticationPrincipal Jwt jwt) {
        return radarService.getSettings(radarId, userId(jwt));
    }

    @PutMapping("/radars/{radarId}/settings")
    public ApiModels.SettingsPayload updateSettings(
            @PathVariable long radarId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ApiModels.SettingsPayload settings) {
        return radarService.updateSettings(radarId, userId(jwt), settings);
    }

    private long userId(Jwt jwt) {
        try {
            return Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid access token.");
        }
    }
}
