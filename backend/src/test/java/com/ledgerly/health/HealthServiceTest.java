package com.ledgerly.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HealthServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-26T12:00:00Z");

    private DataSource dataSource;
    private HealthService service;

    @BeforeEach
    void setUp() {
        dataSource = mock(DataSource.class);
        service = new HealthService(dataSource, Clock.fixed(NOW, ZoneOffset.UTC), "ledgerly", "1.2.3");
    }

    @Test
    void reportsUpWhenDatabaseConnectionIsValid() throws SQLException {
        Connection connection = mock(Connection.class);
        when(connection.isValid(anyInt())).thenReturn(true);
        when(dataSource.getConnection()).thenReturn(connection);

        HealthResponse response = service.check();

        assertThat(response).isEqualTo(new HealthResponse("UP", "ledgerly", "1.2.3", "UP", NOW));
    }

    @Test
    void reportsDegradedWhenConnectionIsInvalid() throws SQLException {
        Connection connection = mock(Connection.class);
        when(connection.isValid(anyInt())).thenReturn(false);
        when(dataSource.getConnection()).thenReturn(connection);

        HealthResponse response = service.check();

        assertThat(response.status()).isEqualTo("DEGRADED");
        assertThat(response.database()).isEqualTo("DOWN");
    }

    @Test
    void reportsDegradedWhenDatabaseIsUnreachable() throws SQLException {
        when(dataSource.getConnection()).thenThrow(new SQLException("connection refused"));

        HealthResponse response = service.check();

        assertThat(response.status()).isEqualTo("DEGRADED");
        assertThat(response.database()).isEqualTo("DOWN");
    }
}
