package com.ledgerly.client;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ledgerly.IntegrationTest;
import org.junit.jupiter.api.Test;

class ClientIntegrationTest extends IntegrationTest {

    private static final String CLIENTS = "/api/v1/clients";
    private static final String NORTHWIND = """
            {"name":"Northwind","email":"billing@northwind.example","address":"1 Main St"}""";

    private Long createClient(String token, String json) throws Exception {
        String body = mockMvc.perform(as(token, withJson(post(CLIENTS), json)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idFrom(body);
    }

    @Test
    void fullCrudLifecycle() throws Exception {
        String token = registerUser();
        Long id = createClient(token, NORTHWIND);

        mockMvc.perform(as(token, get(CLIENTS + "/" + id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Northwind"))
                .andExpect(jsonPath("$.email").value("billing@northwind.example"));

        mockMvc.perform(as(token, withJson(put(CLIENTS + "/" + id), """
                        {"name":"Northwind Traders","email":null,"address":"2 Side St"}""")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Northwind Traders"))
                .andExpect(jsonPath("$.email").doesNotExist());

        mockMvc.perform(as(token, delete(CLIENTS + "/" + id))).andExpect(status().isNoContent());
        mockMvc.perform(as(token, get(CLIENTS + "/" + id))).andExpect(status().isNotFound());
    }

    @Test
    void listIsSortedByNameAndPaginated() throws Exception {
        String token = registerUser();
        createClient(token, "{\"name\":\"charlie\"}");
        createClient(token, "{\"name\":\"Alpha\"}");
        createClient(token, "{\"name\":\"bravo\"}");

        mockMvc.perform(as(token, get(CLIENTS).param("size", "2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Alpha"))
                .andExpect(jsonPath("$.content[1].name").value("bravo"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void createValidatesInput() throws Exception {
        String token = registerUser();

        mockMvc.perform(as(token, withJson(post(CLIENTS), """
                        {"name":"","email":"not-an-email"}""")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void usersCannotSeeOrChangeEachOthersClients() throws Exception {
        String alice = registerUser();
        String bob = registerUser();
        Long aliceClient = createClient(alice, NORTHWIND);

        mockMvc.perform(as(bob, get(CLIENTS + "/" + aliceClient))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, withJson(put(CLIENTS + "/" + aliceClient), "{\"name\":\"Hijacked\"}")))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(bob, delete(CLIENTS + "/" + aliceClient))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get(CLIENTS)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Alice's client is untouched.
        mockMvc.perform(as(alice, get(CLIENTS + "/" + aliceClient)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Northwind"));
    }
}
