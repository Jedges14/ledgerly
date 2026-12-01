package com.ledgerly.agent;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ledgerly.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The agent end to end against real PostgreSQL, with the model replaced by a scripted {@link LlmClient}
 * (no real AI calls in tests). Proves tool calls really change the user's data, and only that user's.
 */
@SpringBootTest(properties = {"ledgerly.agent.base-url=http://llm.test/v1", "ledgerly.agent.model=scripted"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AgentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LlmClient llm;

    private String register() throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"agent-" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\","
                                + "\"businessName\":\"Agent Co\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    private static LlmClient.Reply calls(LlmClient.ToolCall... calls) {
        return new LlmClient.Reply(null, List.of(calls));
    }

    private static LlmClient.Reply text(String content) {
        return new LlmClient.Reply(content, List.of());
    }

    private String chat(String auth, String message) throws Exception {
        return mockMvc.perform(post("/api/v1/agent/chat").header(HttpHeaders.AUTHORIZATION, auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\":[{\"role\":\"user\",\"content\":\"" + message + "\"}]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @Test
    void agentCreatesAClientAndADraftInvoiceThroughTools() throws Exception {
        String auth = register();
        when(llm.modelName()).thenReturn("scripted");
        when(llm.complete(any(), any())).thenReturn(
                calls(new LlmClient.ToolCall("1", "create_client", "{\"name\":\"Northwind\"}")),
                calls(new LlmClient.ToolCall("2", "create_draft_invoice", """
                        {"client_name":"northwind","tax_rate":"8.25","items":[
                          {"description":"Logo design","quantity":"1.5","unit_price":"33.33"}]}""")),
                text("Created Northwind and drafted an invoice."));

        String reply = chat(auth, "Add client Northwind and invoice them for a logo");

        org.assertj.core.api.Assertions.assertThat((List<String>) JsonPath.read(reply, "$.actions[*].summary"))
                .containsExactly("Created client Northwind", "Drafted INV-00001 for Northwind ($54.13)");
        mockMvc.perform(get("/api/v1/invoices").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.content[0].number").value("INV-00001"))
                .andExpect(jsonPath("$.content[0].status").value("DRAFT"))
                .andExpect(jsonPath("$.content[0].total").value("54.13"));
    }

    @Test
    void illegalStatusChangeIsReportedAndNothingChanges() throws Exception {
        String auth = register();
        when(llm.modelName()).thenReturn("scripted");
        when(llm.complete(any(), any())).thenReturn(
                calls(new LlmClient.ToolCall("1", "create_client", "{\"name\":\"Acme\"}")),
                calls(new LlmClient.ToolCall("2", "create_draft_invoice",
                        "{\"client_name\":\"Acme\",\"items\":[{\"description\":\"Work\",\"quantity\":\"1\",\"unit_price\":\"10\"}]}")),
                calls(new LlmClient.ToolCall("3", "update_invoice_status",
                        "{\"invoice_number\":\"INV-00001\",\"status\":\"PAID\"}")),
                text("That invoice must be sent first."));

        String reply = chat(auth, "Create and mark paid");

        org.assertj.core.api.Assertions.assertThat((Boolean) JsonPath.read(reply, "$.actions[2].ok")).isFalse();
        org.assertj.core.api.Assertions.assertThat((String) JsonPath.read(reply, "$.actions[2].summary"))
                .contains("Cannot change invoice status from DRAFT to PAID");
        mockMvc.perform(get("/api/v1/invoices").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.content[0].status").value("DRAFT"));
    }

    @Test
    void agentCannotReachAnotherUsersData() throws Exception {
        String alice = register();
        mockMvc.perform(post("/api/v1/clients").header(HttpHeaders.AUTHORIZATION, alice)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Alice Secret Client\"}"))
                .andExpect(status().isCreated());
        String bob = register();
        when(llm.modelName()).thenReturn("scripted");
        when(llm.complete(any(), any())).thenReturn(
                calls(new LlmClient.ToolCall("1", "list_clients", "{}"),
                        new LlmClient.ToolCall("2", "create_draft_invoice",
                                "{\"client_name\":\"Alice Secret Client\",\"items\":[{\"description\":\"x\",\"quantity\":\"1\",\"unit_price\":\"1\"}]}")),
                text("I couldn't find that client."));

        String reply = chat(bob, "Invoice Alice Secret Client");

        org.assertj.core.api.Assertions.assertThat((String) JsonPath.read(reply, "$.actions[0].summary"))
                .isEqualTo("Looked up 0 client(s)");
        org.assertj.core.api.Assertions.assertThat((Boolean) JsonPath.read(reply, "$.actions[1].ok")).isFalse();
    }

    @Test
    void badToolArgumentsAreHandledNotThrown() throws Exception {
        String auth = register();
        when(llm.modelName()).thenReturn("scripted");
        when(llm.complete(any(), any())).thenReturn(
                calls(new LlmClient.ToolCall("1", "create_client", "{not json"),
                        new LlmClient.ToolCall("2", "create_client", "{\"name\":\"\"}"),
                        new LlmClient.ToolCall("3", "drop_database", "{}")),
                text("Sorry, something was wrong with those requests."));

        String reply = chat(auth, "do weird things");

        org.assertj.core.api.Assertions.assertThat((List<Boolean>) JsonPath.read(reply, "$.actions[*].ok"))
                .containsExactly(false, false, false);
    }

    @Test
    void statusAndValidation() throws Exception {
        String auth = register();
        when(llm.modelName()).thenReturn("scripted");

        mockMvc.perform(get("/api/v1/agent/status").header(HttpHeaders.AUTHORIZATION, auth))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.model").value("scripted"));
        mockMvc.perform(post("/api/v1/agent/chat").header(HttpHeaders.AUTHORIZATION, auth)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"messages\":[]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/agent/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messages\":[{\"role\":\"user\",\"content\":\"hi\"}]}"))
                .andExpect(status().isUnauthorized());
    }
}
