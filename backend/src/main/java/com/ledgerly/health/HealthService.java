package com.ledgerly.health;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

    static final String UP = "UP";
    static final String DOWN = "DOWN";
    static final String DEGRADED = "DEGRADED";
    private static final int DB_TIMEOUT_SECONDS = 2;
    private static final Logger log = LoggerFactory.getLogger(HealthService.class);

    private final DataSource dataSource;
    private final Clock clock;
    private final String serviceName;
    private final String version;

    public HealthService(DataSource dataSource,
                         Clock clock,
                         @Value("${spring.application.name}") String serviceName,
                         @Value("${ledgerly.version}") String version) {
        this.dataSource = dataSource;
        this.clock = clock;
        this.serviceName = serviceName;
        this.version = version;
    }

    public HealthResponse check() {
        String database = databaseStatus();
        String status = UP.equals(database) ? UP : DEGRADED;
        return new HealthResponse(status, serviceName, version, database, Instant.now(clock));
    }

    private String databaseStatus() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(DB_TIMEOUT_SECONDS) ? UP : DOWN;
        } catch (SQLException e) {
            log.warn("Database health check failed: {}", e.getMessage());
            return DOWN;
        }
    }
}
