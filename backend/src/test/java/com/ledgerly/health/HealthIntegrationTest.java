package com.ledgerly.health;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ledgerly.IntegrationTest;
import org.junit.jupiter.api.Test;

class HealthIntegrationTest extends IntegrationTest {

    @Test
    void reportsUpAgainstRealPostgresWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"));
    }

    @Test
    void servesOpenApiDescriptionWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/health'].get.summary").value("Get service health"))
                .andExpect(jsonPath("$.paths['/api/v1/clients'].post.summary").value("Create a client"));
    }
}
