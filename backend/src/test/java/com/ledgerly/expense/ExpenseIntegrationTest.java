package com.ledgerly.expense;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.ledgerly.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExpenseIntegrationTest extends IntegrationTest {

    private static final String EXPENSES = "/api/v1/expenses";

    private Long categoryId(String token, String name) throws Exception {
        String body = mockMvc.perform(as(token, get("/api/v1/expense-categories")))
                .andReturn().getResponse().getContentAsString();
        List<Map<String, Object>> categories = JsonPath.read(body, "$");
        return categories.stream().filter(c -> name.equals(c.get("name")))
                .map(c -> ((Number) c.get("id")).longValue()).findFirst().orElseThrow();
    }

    private Long create(String token, Long categoryId, String vendor, String amount, String date) throws Exception {
        String body = mockMvc.perform(as(token, withJson(post(EXPENSES), """
                        {"categoryId":%d,"vendor":"%s","amount":"%s","expenseDate":"%s"}"""
                        .formatted(categoryId, vendor, amount, date))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idFrom(body);
    }

    @Test
    void categoriesAreSeededAndSorted() throws Exception {
        String token = registerUser();

        mockMvc.perform(as(token, get("/api/v1/expense-categories")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(9))
                .andExpect(jsonPath("$[0].name").value("Advertising"));
    }

    @Test
    void crudLifecycle() throws Exception {
        String token = registerUser();
        Long meals = categoryId(token, "Meals");
        Long travel = categoryId(token, "Travel");
        Long id = create(token, meals, "Cafe Nero", "8.5", "2026-11-28");

        mockMvc.perform(as(token, get(EXPENSES + "/" + id)))
                .andExpect(jsonPath("$.amount").value("8.50"))
                .andExpect(jsonPath("$.categoryName").value("Meals"));

        mockMvc.perform(as(token, withJson(put(EXPENSES + "/" + id), """
                        {"categoryId":%d,"vendor":"Uber","amount":"23.10","expenseDate":"2026-11-27","notes":"Airport"}"""
                        .formatted(travel))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vendor").value("Uber"))
                .andExpect(jsonPath("$.categoryName").value("Travel"))
                .andExpect(jsonPath("$.notes").value("Airport"));

        mockMvc.perform(as(token, delete(EXPENSES + "/" + id))).andExpect(status().isNoContent());
        mockMvc.perform(as(token, get(EXPENSES + "/" + id))).andExpect(status().isNotFound());
    }

    @Test
    void listFiltersByCategoryAndInclusiveDateRange() throws Exception {
        String token = registerUser();
        Long meals = categoryId(token, "Meals");
        Long software = categoryId(token, "Software");
        create(token, meals, "Lunch", "12.00", "2026-10-31");
        create(token, meals, "Dinner", "40.00", "2026-11-01");
        create(token, software, "GitHub", "4.00", "2026-11-15");
        create(token, meals, "Coffee", "3.50", "2026-11-30");

        mockMvc.perform(as(token, get(EXPENSES)))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].vendor").value("Coffee"));
        mockMvc.perform(as(token, get(EXPENSES).param("categoryId", meals.toString())))
                .andExpect(jsonPath("$.totalElements").value(3));
        mockMvc.perform(as(token, get(EXPENSES).param("from", "2026-11-01").param("to", "2026-11-30")))
                .andExpect(jsonPath("$.totalElements").value(3));
        mockMvc.perform(as(token, get(EXPENSES).param("categoryId", meals.toString())
                        .param("from", "2026-11-01").param("to", "2026-11-29")))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].vendor").value("Dinner"));
        mockMvc.perform(as(token, get(EXPENSES).param("from", "2026-12-01").param("to", "2026-11-01")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(as(token, get(EXPENSES).param("from", "not-a-date")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void validation() throws Exception {
        String token = registerUser();

        mockMvc.perform(as(token, withJson(post(EXPENSES), """
                        {"categoryId":null,"vendor":"","amount":"0","expenseDate":null}""")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.categoryId").exists())
                .andExpect(jsonPath("$.errors.vendor").exists())
                .andExpect(jsonPath("$.errors.amount").exists())
                .andExpect(jsonPath("$.errors.expenseDate").exists());
        mockMvc.perform(as(token, withJson(post(EXPENSES), """
                        {"categoryId":99999,"vendor":"X","amount":"1.00","expenseDate":"2026-11-01"}""")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.categoryId").value("Unknown category"));
    }

    @Test
    void usersCannotSeeOrChangeEachOthersExpenses() throws Exception {
        String alice = registerUser();
        String bob = registerUser();
        Long meals = categoryId(alice, "Meals");
        Long id = create(alice, meals, "Lunch", "12.00", "2026-11-01");

        mockMvc.perform(as(bob, get(EXPENSES + "/" + id))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, withJson(put(EXPENSES + "/" + id), """
                        {"categoryId":%d,"vendor":"X","amount":"1.00","expenseDate":"2026-11-01"}""".formatted(meals))))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(bob, delete(EXPENSES + "/" + id))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get(EXPENSES))).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(as(alice, get(EXPENSES + "/" + id))).andExpect(jsonPath("$.vendor").value("Lunch"));
    }
}
