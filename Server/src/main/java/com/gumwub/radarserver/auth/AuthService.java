package com.gumwub.radarserver.auth;

import com.gumwub.radarserver.api.ApiModels;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class AuthService {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration tokenTtl;

    public AuthService(
            JdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            @Value("${radar.jwt.token-ttl:PT30M}") Duration tokenTtl) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        if (tokenTtl.isZero() || tokenTtl.isNegative()) {
            throw new IllegalArgumentException("JWT token lifetime must be positive.");
        }
        this.tokenTtl = tokenTtl;
    }

    public ApiModels.LoginResponse login(ApiModels.LoginRequest request) {
        String username = request.username().trim();
        List<UserAccount> accounts = jdbc.query(
                "SELECT id, username, password_hash, client_type FROM users WHERE username = ?",
                (rs, rowNum) -> new UserAccount(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("password_hash"),
                        rs.getString("client_type")),
                username);
        if (accounts.isEmpty() || !passwordEncoder.matches(request.password(), accounts.get(0).passwordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Username or password is incorrect.");
        }

        UserAccount account = accounts.get(0);
        Instant issuedAt = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("radar-system")
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(tokenTtl))
                .subject(Long.toString(account.id()))
                .claim("username", account.username())
                .claim("clientType", account.clientType())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new ApiModels.LoginResponse(token, "Bearer", tokenTtl.toSeconds());
    }

    record UserAccount(long id, String username, String passwordHash, String clientType) {}
}
