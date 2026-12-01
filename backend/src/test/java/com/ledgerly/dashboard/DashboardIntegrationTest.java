package com.ledgerly.dashboard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ledgerly.IntegrationTest;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class DashboardIntegrationTest extends IntegrationTest {

    private Long create(String token, String path, String json) throws Exception {
        return idFrom(mockMvc.perform(as(token, withJson(post(path), json)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
    }

    private void move(String token, Long invoice, String target) throws Exception {
        mockMvc.perform(as(token, withJson(post("/api/v1/invoices/" + invoice + "/status"),
                "{\"status\":\"" + target + "\"}"))).andExpect(status().isOk());
    }

    private Long invoice(String token, Long client, String unitPrice) throws Exception {
        return create(token, "/api/v1/invoices", """
                {"clientId":%d,"issueDate":"2026-11-01","dueDate":"2026-12-01","taxRate":"10",
                 "lineItems":[{"description":"Work","quantity":"1","unitPrice":"%s"}]}""".formatted(client, unitPrice));
    }

    @Test
    void summaryReflectsPaidOutstandingAndExpenses() throws Exception {
        String token = registerUser();
        Long client = create(token, "/api/v1/clients", "{\"name\":\"Northwind\"}");
        Long paid = invoice(token, client, "100.00");
        Long sent = invoice(token, client, "200.00");
        Long overdue = invoice(token, client, "50.00");
        invoice(token, client, "999.00"); // stays DRAFT: not revenue, not outstanding
        move(token, paid, "SENT");
        move(token, paid, "PAID");
        move(token, sent, "SENT");
        move(token, overdue, "SENT");
        move(token, overdue, "OVERDUE");

        String today = LocalDate.now(ZoneOffset.UTC).toString();
        create(token, "/api/v1/expenses", """
                {"categoryId":1,"vendor":"Ads Co","amount":"30.00","expenseDate":"%s"}""".formatted(today));
        create(token, "/api/v1/expenses", """
                {"categoryId":1,"vendor":"Ads Co","amount":"12.50","expenseDate":"%s"}""".formatted(today));

        mockMvc.perform(as(token, get("/api/v1/dashboard/summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value(YearMonth.now(ZoneOffset.UTC).toString()))
                .andExpect(jsonPath("$.revenue").value("110.00"))
                .andExpect(jsonPath("$.outstandingTotal").value("275.00"))
                .andExpect(jsonPath("$.outstandingCount").value(2))
                .andExpect(jsonPath("$.overdueCount").value(1))
                .andExpect(jsonPath("$.expensesTotal").value("42.50"))
                .andExpect(jsonPath("$.net").value("67.50"))
                .andExpect(jsonPath("$.expensesByCategory[0].category").value("Advertising"))
                .andExpect(jsonPath("$.expensesByCategory[0].total").value("42.50"));

        // A month with no activity: revenue 0, but outstanding invoices are still outstanding.
        mockMvc.perform(as(token, get("/api/v1/dashboard/summary").param("month", "2020-01")))
                .andExpect(jsonPath("$.revenue").value("0.00"))
                .andExpect(jsonPath("$.outstandingCount").value(2))
                .andExpect(jsonPath("$.expensesByCategory").isEmpty());
    }

    @Test
    void anotherUsersDataIsNotIncluded() throws Exception {
        String alice = registerUser();
        Long client = create(alice, "/api/v1/clients", "{\"name\":\"Northwind\"}");
        Long inv = invoice(alice, client, "100.00");
        move(alice, inv, "SENT");

        String bob = registerUser();
        mockMvc.perform(as(bob, get("/api/v1/dashboard/summary")))
                .andExpect(jsonPath("$.outstandingCount").value(0))
                .andExpect(jsonPath("$.revenue").value("0.00"));
    }

    @Test
    void invalidMonthIsABadRequest() throws Exception {
        String token = registerUser();

        mockMvc.perform(as(token, get("/api/v1/dashboard/summary").param("month", "November")))
                .andExpect(status().isBadRequest());
    }
}
