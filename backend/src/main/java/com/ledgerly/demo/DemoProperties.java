package com.ledgerly.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Demo account seeding (off by default). The password always comes from the environment. */
@ConfigurationProperties("ledgerly.demo")
public record DemoProperties(boolean enabled, String email, String password) {
}
