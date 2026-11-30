package com.ledgerly.invoice;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ledgerly.IntegrationTest;
import org.junit.jupiter.api.Test;

class InvoiceIntegrationTest extends IntegrationTest {

    private static final String INVOICES = "/api/v1/invoices";

    private Long createClient(String token, String name) throws Exception {
        String body = mockMvc.perform(as(token, withJson(post("/api/v1/clients"), "{\"name\":\"" + name + "\"}")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idFrom(body);
    }

    private static String invoiceJson(Long clientId, String issueDate, String dueDate) {
        return """
                {"clientId":%d,"issueDate":"%s","dueDate":"%s","taxRate":"8.25","notes":"Net 30",
                 "lineItems":[
                   {"description":"Logo design","quantity":"1.5","unitPrice":"33.33"},
                   {"description":"Hosting","quantity":"12","unitPrice":"10.00"}]}"""
                .formatted(clientId, issueDate, dueDate);
    }

    private Long createInvoice(String token, Long clientId, String issueDate) throws Exception {
        String body = mockMvc.perform(as(token, withJson(post(INVOICES), invoiceJson(clientId, issueDate, "2026-12-31"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idFrom(body);
    }

    private void changeStatus(String token, Long id, String status, int expected) throws Exception {
        mockMvc.perform(as(token, withJson(post(INVOICES + "/" + id + "/status"), "{\"status\":\"" + status + "\"}")))
                .andExpect(status().is(expected));
    }

    @Test
    void createReturnsComputedTotalsAsDecimalStrings() throws Exception {
        String token = registerUser();
        Long client = createClient(token, "Northwind");

        mockMvc.perform(as(token, withJson(post(INVOICES), invoiceJson(client, "2026-11-29", "2026-12-29"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number").value("INV-00001"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.clientName").value("Northwind"))
                .andExpect(jsonPath("$.lineItems[0].lineTotal").value("50.00"))   // 1.5 × 33.33 = 49.995 → 50.00
                .andExpect(jsonPath("$.lineItems[1].lineTotal").value("120.00"))
                .andExpect(jsonPath("$.subtotal").value("170.00"))
                .andExpect(jsonPath("$.tax").value("14.03"))                      // 170 × 8.25% = 14.025 → 14.03
                .andExpect(jsonPath("$.total").value("184.03"))
                .andExpect(jsonPath("$.allowedTransitions[0]").value("SENT"));
    }

    @Test
    void numbersIncreasePerUser() throws Exception {
        String token = registerUser();
        Long client = createClient(token, "Northwind");
        createInvoice(token, client, "2026-11-01");
        Long second = createInvoice(token, client, "2026-11-02");

        mockMvc.perform(as(token, get(INVOICES + "/" + second))).andExpect(jsonPath("$.number").value("INV-00002"));

        // Another user starts again at 1.
        String other = registerUser();
        Long otherClient = createClient(other, "Contoso");
        Long otherFirst = createInvoice(other, otherClient, "2026-11-01");
        mockMvc.perform(as(other, get(INVOICES + "/" + otherFirst))).andExpect(jsonPath("$.number").value("INV-00001"));
    }

    @Test
    void lifecycleDraftSentPaidAndIllegalTransitionsReturn409() throws Exception {
        String token = registerUser();
        Long id = createInvoice(token, createClient(token, "Northwind"), "2026-11-29");

        changeStatus(token, id, "PAID", 409);   // DRAFT → PAID is illegal
        changeStatus(token, id, "SENT", 200);
        // Once sent, the invoice is locked for edits and deletes.
        mockMvc.perform(as(token, withJson(put(INVOICES + "/" + id),
                        invoiceJson(createClient(token, "Other"), "2026-11-29", "2026-12-29"))))
                .andExpect(status().isConflict());
        mockMvc.perform(as(token, delete(INVOICES + "/" + id))).andExpect(status().isConflict());
        changeStatus(token, id, "PAID", 200);
        changeStatus(token, id, "SENT", 409);   // PAID is terminal

        mockMvc.perform(as(token, get(INVOICES + "/" + id)))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.allowedTransitions").isEmpty());
    }

    @Test
    void draftCanBeEditedAndDeleted() throws Exception {
        String token = registerUser();
        Long client = createClient(token, "Northwind");
        Long id = createInvoice(token, client, "2026-11-29");

        mockMvc.perform(as(token, withJson(put(INVOICES + "/" + id), """
                        {"clientId":%d,"issueDate":"2026-11-29","dueDate":"2026-12-15","taxRate":"0",
                         "lineItems":[{"description":"Consulting","quantity":"3","unitPrice":"100"}]}"""
                        .formatted(client))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineItems.length()").value(1))
                .andExpect(jsonPath("$.total").value("300.00"))
                .andExpect(jsonPath("$.number").value("INV-00001"));

        mockMvc.perform(as(token, delete(INVOICES + "/" + id))).andExpect(status().isNoContent());
        mockMvc.perform(as(token, get(INVOICES + "/" + id))).andExpect(status().isNotFound());
    }

    @Test
    void listFiltersByStatusAndClientAndPaginates() throws Exception {
        String token = registerUser();
        Long northwind = createClient(token, "Northwind");
        Long contoso = createClient(token, "Contoso");
        Long a = createInvoice(token, northwind, "2026-11-01");
        createInvoice(token, northwind, "2026-11-02");
        createInvoice(token, contoso, "2026-11-03");
        changeStatus(token, a, "SENT", 200);

        mockMvc.perform(as(token, get(INVOICES)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].issueDate").value("2026-11-03")); // newest first
        mockMvc.perform(as(token, get(INVOICES).param("status", "SENT")))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(a));
        mockMvc.perform(as(token, get(INVOICES).param("clientId", northwind.toString())))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(as(token, get(INVOICES).param("status", "DRAFT").param("clientId", contoso.toString())))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(as(token, get(INVOICES).param("size", "2").param("page", "1")))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(as(token, get(INVOICES).param("status", "NOT_A_STATUS")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void validationErrors() throws Exception {
        String token = registerUser();
        Long client = createClient(token, "Northwind");

        mockMvc.perform(as(token, withJson(post(INVOICES), """
                        {"clientId":%d,"issueDate":"2026-11-29","dueDate":"2026-12-29","taxRate":"150",
                         "lineItems":[{"description":"","quantity":"0","unitPrice":"-1"}]}""".formatted(client))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.taxRate").exists())
                .andExpect(jsonPath("$.errors['lineItems[0].description']").exists())
                .andExpect(jsonPath("$.errors['lineItems[0].quantity']").exists())
                .andExpect(jsonPath("$.errors['lineItems[0].unitPrice']").exists());

        mockMvc.perform(as(token, withJson(post(INVOICES), """
                        {"clientId":%d,"issueDate":"2026-11-29","dueDate":"2026-12-29","taxRate":"0",
                         "lineItems":[]}""".formatted(client))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.lineItems").exists());

        mockMvc.perform(as(token, withJson(post(INVOICES), invoiceJson(client, "2026-12-01", "2026-11-01"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.dueDate").exists());
    }

    @Test
    void usersCannotReachEachOthersInvoicesOrClients() throws Exception {
        String alice = registerUser();
        String bob = registerUser();
        Long aliceClient = createClient(alice, "Northwind");
        Long aliceInvoice = createInvoice(alice, aliceClient, "2026-11-29");

        mockMvc.perform(as(bob, get(INVOICES + "/" + aliceInvoice))).andExpect(status().isNotFound());
        changeStatus(bob, aliceInvoice, "SENT", 404);
        mockMvc.perform(as(bob, delete(INVOICES + "/" + aliceInvoice))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get(INVOICES))).andExpect(jsonPath("$.totalElements").value(0));
        // Bob can't attach Alice's client to his own invoice.
        mockMvc.perform(as(bob, withJson(post(INVOICES), invoiceJson(aliceClient, "2026-11-29", "2026-12-29"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.clientId").value("Unknown client"));

        mockMvc.perform(as(alice, get(INVOICES + "/" + aliceInvoice))).andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void clientWithInvoicesCannotBeDeleted() throws Exception {
        String token = registerUser();
        Long client = createClient(token, "Northwind");
        createInvoice(token, client, "2026-11-29");

        mockMvc.perform(as(token, delete("/api/v1/clients/" + client))).andExpect(status().isConflict());
    }
}
