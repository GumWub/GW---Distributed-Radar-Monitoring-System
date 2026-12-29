package com.gumwub.radarserver.radar;

import com.gumwub.radarserver.api.ApiModels;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Service
public class RadarService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public RadarService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    public List<ApiModels.RadarResponse> listOwned(long userId) {
        return jdbc.query(
                "SELECT id, name FROM radars WHERE admin_id = ? ORDER BY id",
                (rs, rowNum) -> radarResponse(rs.getLong("id"), rs.getString("name")),
                userId);
    }

    public List<ApiModels.RadarResponse> listAvailableToClaim() {
        return jdbc.query(
                "SELECT id, name FROM radars WHERE admin_id IS NULL ORDER BY id",
                (rs, rowNum) -> radarResponse(rs.getLong("id"), rs.getString("name")));
    }

    public ApiModels.RadarResponse claim(long radarId, long userId) {
        int updated = jdbc.update(
                "UPDATE radars SET admin_id = ? WHERE id = ? AND admin_id IS NULL",
                userId, radarId);
        if (updated == 1) {
            ApiModels.RadarResponse claimed = getOwnedRadar(radarId, userId);
            if (claimed == null) {
                throw new IllegalStateException("Radar ownership changed while completing a claim.");
            }
            return claimed;
        }
        if (!radarExists(radarId)) {
            throw notFound("Radar not found.");
        }
        if (isOwnedBy(radarId, userId)) {
            return getOwnedRadar(radarId, userId);
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Radar is already assigned.");
    }

    public ApiModels.SettingsPayload getSettings(long radarId, long userId) {
        String json = jdbc.query(
                "SELECT rs.settings::text FROM radar_settings rs " +
                        "JOIN radars r ON r.id = rs.radar_id " +
                        "WHERE r.id = ? AND r.admin_id = ?",
                rs -> rs.next() ? rs.getString(1) : null,
                radarId, userId);
        if (json == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Settings have not been initialized for this radar.");
        }
        try {
            ApiModels.SettingsPayload settings =
                    objectMapper.readValue(json, ApiModels.SettingsPayload.class);
            validateStoredSettings(settings);
            return settings;
        } catch (JacksonException | IllegalArgumentException exception) {
            throw new IllegalStateException("Stored settings are invalid for radar " + radarId, exception);
        }
    }

    public ApiModels.SettingsPayload updateSettings(
            long radarId, long userId, ApiModels.SettingsPayload settings) {
        requireOwnership(radarId, userId);
        String json;
        try {
            json = objectMapper.writeValueAsString(settings);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not encode radar settings.", exception);
        }
        int updated = jdbc.update(
                "UPDATE radar_settings rs SET settings = CAST(? AS jsonb), updated_by = ?, updated_at = NOW() " +
                        "FROM radars r WHERE rs.radar_id = r.id AND r.id = ? AND r.admin_id = ?",
                json, userId, radarId, userId);
        if (updated == 0) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Settings have not been initialized for this radar.");
        }
        return settings;
    }

    public ApiModels.ReadingResponse getLatestReading(long radarId, long userId) {
        ReadingRow row = jdbc.query(
                "SELECT scan.result::text, scan.scanned_at FROM radar_last_scan scan " +
                        "JOIN radars r ON r.id = scan.radar_id " +
                        "WHERE r.id = ? AND r.admin_id = ?",
                rs -> rs.next()
                        ? new ReadingRow(rs.getString(1), rs.getTimestamp(2))
                        : null,
                radarId, userId);
        if (row == null || row.resultJson() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No scan is available for this radar.");
        }

        try {
            JsonNode result = objectMapper.readTree(row.resultJson());
            double distance = number(result, "distanceCm", "distance");
            double angle = number(result, "angleDegrees", "angle");
            if (!Double.isFinite(distance) || distance < 0
                    || !Double.isFinite(angle) || angle < 0 || angle > 180) {
                throw new IllegalArgumentException("Stored reading is outside the API range.");
            }
            Timestamp scannedAt = row.scannedAt();
            return new ApiModels.ReadingResponse(
                    distance, angle, scannedAt == null ? null : scannedAt.toInstant());
        } catch (JacksonException | IllegalArgumentException exception) {
            throw new IllegalStateException("Stored scan is invalid for radar " + radarId, exception);
        }
    }

    private ApiModels.RadarResponse getOwnedRadar(long radarId, long userId) {
        return jdbc.query(
                "SELECT id, name FROM radars WHERE id = ? AND admin_id = ?",
                rs -> rs.next() ? radarResponse(rs.getLong("id"), rs.getString("name")) : null,
                radarId, userId);
    }

    private ApiModels.RadarResponse radarResponse(long id, String name) {
        String idString = Long.toString(id);
        return new ApiModels.RadarResponse(idString, name == null || name.isBlank() ? idString : name);
    }

    private void requireOwnership(long radarId, long userId) {
        if (!isOwnedBy(radarId, userId)) {
            throw notFound("Radar not found.");
        }
    }

    private boolean isOwnedBy(long radarId, long userId) {
        Boolean found = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM radars WHERE id = ? AND admin_id = ?)",
                Boolean.class, radarId, userId);
        return Boolean.TRUE.equals(found);
    }

    private boolean radarExists(long radarId) {
        Boolean found = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM radars WHERE id = ?)",
                Boolean.class, radarId);
        return Boolean.TRUE.equals(found);
    }

    private double number(JsonNode node, String primary, String alternate) {
        JsonNode value = node.has(primary) ? node.get(primary) : node.get(alternate);
        if (value == null || !value.isNumber()) {
            throw new IllegalArgumentException("Stored reading is missing " + primary + ".");
        }
        return value.doubleValue();
    }

    private void validateStoredSettings(ApiModels.SettingsPayload settings) {
        if (settings.robotCoverage() == null || settings.robotCoverage() < 0 || settings.robotCoverage() > 100
                || settings.motorSweepDegrees() == null
                || settings.motorSweepDegrees() < 0 || settings.motorSweepDegrees() > 180
                || settings.sensitivityCm() == null
                || settings.sensitivityCm() < 2 || settings.sensitivityCm() > 400) {
            throw new IllegalArgumentException("Stored settings are outside the API range.");
        }
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private record ReadingRow(String resultJson, Timestamp scannedAt) {}
}
