package com.ledgerly.auth;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("ledgerly.cors")
public record CorsProperties(List<String> allowedOrigins) {
}
