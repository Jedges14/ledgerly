package com.ledgerly.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ledgerly.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class AuthIntegrationTest extends IntegrationTest {

    private static final String REGISTER = "/api/v1/auth/register";
    private static final String LOGIN = "/api/v1/auth/login";

    @Test
    void registerReturnsTokenAndProfileWithoutPasswordHash() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(withJson(post(REGISTER), """
                        {"email":"%s","password":"password123","businessName":"Acme"}""".formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.businessName").value("Acme"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void registerWithDuplicateEmailReturns409EvenWithDifferentCase() throws Exception {
        String email = uniqueEmail();
        String body = """
                {"email":"%s","password":"password123","businessName":"Acme"}""";
        mockMvc.perform(withJson(post(REGISTER), body.formatted(email))).andExpect(status().isCreated());

        mockMvc.perform(withJson(post(REGISTER), body.formatted(email.toUpperCase())))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void registerWithInvalidInputReturnsProblemWithFieldErrors() throws Exception {
        mockMvc.perform(withJson(post(REGISTER), """
                        {"email":"not-an-email","password":"short","businessName":""}"""))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.businessName").exists());
    }

    @Test
    void malformedJsonReturns400WithoutStackTrace() throws Exception {
        mockMvc.perform(withJson(post(REGISTER), "{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void loginReturnsTokenThatWorksForMe() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(withJson(post(REGISTER), """
                {"email":"%s","password":"password123","businessName":"Acme"}""".formatted(email)));

        String response = mockMvc.perform(withJson(post(LOGIN), """
                        {"email":"%s","password":"password123"}""".formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = com.jayway.jsonpath.JsonPath.read(response, "$.accessToken");

        mockMvc.perform(as(token, get("/api/v1/auth/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveIdentical401() throws Exception {
        String email = uniqueEmail();
        mockMvc.perform(withJson(post(REGISTER), """
                {"email":"%s","password":"password123","businessName":"Acme"}""".formatted(email)));

        mockMvc.perform(withJson(post(LOGIN), """
                        {"email":"%s","password":"wrong-password"}""".formatted(email)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
        mockMvc.perform(withJson(post(LOGIN), """
                        {"email":"%s","password":"password123"}""".formatted(uniqueEmail())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void protectedEndpointsRequireAValidToken() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mockMvc.perform(as("not-a-real-token", get("/api/v1/clients")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corsAllowsOnlyTheConfiguredFrontendOrigin() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .options("/api/v1/clients")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .options("/api/v1/clients")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
