package com.gumwub.radarserver.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BootstrapAdmin {
    private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;
    private final String clientType;

    public BootstrapAdmin(
            JdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            @Value("${radar.bootstrap-admin.username:}") String username,
            @Value("${radar.bootstrap-admin.password:}") String password,
            @Value("${radar.bootstrap-admin.client-type:mobile}") String clientType) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.username = username.trim();
        this.password = password;
        this.clientType = clientType;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void createInitialAccountIfConfigured() {
        if (username.isEmpty() && password.isEmpty()) {
            log.info("Bootstrap admin not configured; no application account was created.");
            return;
        }
        if (username.isEmpty() || password.isEmpty()) {
            throw new IllegalStateException(
                    "Set both BOOTSTRAP_ADMIN_USERNAME and BOOTSTRAP_ADMIN_PASSWORD, or neither.");
        }
        if (!clientType.equals("mobile") && !clientType.equals("web")) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_CLIENT_TYPE must be mobile or web.");
        }
        int inserted = jdbc.update(
                "INSERT INTO users (username, password_hash, client_type) VALUES (?, ?, ?) " +
                        "ON CONFLICT (username) DO NOTHING",
                username, passwordEncoder.encode(password), clientType);
        if (inserted == 1) {
            log.info("Created bootstrap application account '{}'.", username);
        } else {
            log.info("Bootstrap account '{}' already exists; its password was not changed.", username);
        }
    }
}
