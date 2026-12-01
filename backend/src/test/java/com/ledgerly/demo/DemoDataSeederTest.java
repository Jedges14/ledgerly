package com.ledgerly.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.ledgerly.TestcontainersConfiguration;
import com.ledgerly.client.ClientRepository;
import com.ledgerly.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "ledgerly.demo.enabled=true",
        "ledgerly.demo.email=demo@ledgerly.test",
        "ledgerly.demo.password=demo-password-123"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DemoDataSeederTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DemoDataSeeder seeder;
    @Autowired
    private UserRepository users;
    @Autowired
    private ClientRepository clients;

    @Test
    void demoUserCanLogInAndSeesSeededData() throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"demo@ledgerly.test\",\"password\":\"demo-password-123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");
        String auth = "Bearer " + token;

        mockMvc.perform(get("/api/v1/clients").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.totalElements").value(3));
        mockMvc.perform(get("/api/v1/invoices").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.totalElements").value(5));
        mockMvc.perform(get("/api/v1/invoices").param("status", "OVERDUE").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/dashboard/summary").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outstandingCount").value(2))
                .andExpect(jsonPath("$.expensesByCategory").isNotEmpty());
    }

    @Test
    void recentExpensesStayInTheCurrentMonthEvenOnTheFirst() {
        java.time.LocalDate first = java.time.LocalDate.of(2026, 12, 1);
        assertThat(DemoDataSeeder.thisMonth(first, 5)).isEqualTo(first);
        assertThat(DemoDataSeeder.thisMonth(java.time.LocalDate.of(2026, 12, 20), 5))
                .isEqualTo(java.time.LocalDate.of(2026, 12, 15));
    }

    @Test
    void runningAgainDoesNotDuplicateData() throws Exception {
        long clientsBefore = clients.count();

        seeder.run(null);

        assertThat(clients.count()).isEqualTo(clientsBefore);
        assertThat(users.existsByEmail("demo@ledgerly.test")).isTrue();
    }
}
