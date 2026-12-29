package com.gumwub.radarserver.radar;

import com.gumwub.radarserver.api.ApiModels;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RadarServiceTest {
    @Test
    void nonOwnerCannotUpdateRadarSettings() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ObjectMapper objectMapper = mock(ObjectMapper.class);
        when(jdbc.queryForObject(contains("EXISTS"), eq(Boolean.class), eq(7L), eq(42L)))
                .thenReturn(false);
        RadarService service = new RadarService(jdbc, objectMapper);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.updateSettings(7, 42,
                        new ApiModels.SettingsPayload(50, 90, 80)));

        assertEquals(404, exception.getStatusCode().value());
        verify(jdbc, never()).update(any(String.class), any(Object[].class));
    }
}
