package com.gumwub.radarserver.auth;

import com.gumwub.radarserver.api.ApiModels;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    private JdbcTemplate jdbc;
    private BCryptPasswordEncoder passwordEncoder;
    private AuthService authService;
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        passwordEncoder = new BCryptPasswordEncoder();
        SecretKey key = new SecretKeySpec(new byte[32], "HmacSHA256");
        authService = new AuthService(
                jdbc,
                passwordEncoder,
                new NimbusJwtEncoder(new ImmutableSecret<>(key)),
                Duration.ofMinutes(30));
        jwtDecoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Test
    void loginReturnsBearerTokenForValidCredentials() {
        when(jdbc.query(
                eq("SELECT id, username, password_hash, client_type FROM users WHERE username = ?"),
                org.mockito.ArgumentMatchers.<RowMapper<AuthService.UserAccount>>any(),
                eq("alice")))
                .thenReturn(List.of(new AuthService.UserAccount(
                        42, "alice", passwordEncoder.encode(" correct horse "), "mobile")));

        ApiModels.LoginResponse response = authService.login(
                new ApiModels.LoginRequest(" alice ", " correct horse "));

        Jwt decoded = jwtDecoder.decode(response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(1800, response.expiresIn());
        assertEquals("42", decoded.getSubject());
        assertEquals("alice", decoded.getClaimAsString("username"));
    }

    @Test
    void loginDoesNotRevealWhetherUsernameExists() {
        when(jdbc.query(
                eq("SELECT id, username, password_hash, client_type FROM users WHERE username = ?"),
                org.mockito.ArgumentMatchers.<RowMapper<AuthService.UserAccount>>any(),
                eq("alice")))
                .thenReturn(List.of());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login(new ApiModels.LoginRequest("alice", "wrong")));

        assertEquals(401, exception.getStatusCode().value());
    }
}
