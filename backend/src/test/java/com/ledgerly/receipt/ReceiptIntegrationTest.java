package com.ledgerly.receipt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.ledgerly.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/** Upload → async extraction (FakeReceiptExtractor) → poll → create an expense from the result. */
class ReceiptIntegrationTest extends IntegrationTest {

    private Long upload(String token, byte[] bytes, String filename) throws Exception {
        String body = mockMvc.perform(as(token, multipart("/api/v1/receipts")
                        .file(new MockMultipartFile("file", filename, "application/octet-stream", bytes))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        return idFrom(body);
    }

    private String awaitProcessed(String token, Long id) throws Exception {
        for (int i = 0; i < 100; i++) {
            String body = mockMvc.perform(as(token, get("/api/v1/receipts/" + id)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            if (!"PENDING".equals(JsonPath.read(body, "$.status"))) {
                return body;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Receipt " + id + " still PENDING after 10s");
    }

    @Test
    void uploadIsExtractedAsynchronouslyAndPrefillsAnExpense() throws Exception {
        String token = registerUser();
        Long id = upload(token, TestImages.png(), "receipt.png");

        String receipt = awaitProcessed(token, id);
        assertThat((String) JsonPath.read(receipt, "$.status")).isEqualTo("EXTRACTED");
        assertThat((String) JsonPath.read(receipt, "$.extracted.vendor")).isEqualTo(FakeReceiptExtractor.VENDOR);
        assertThat((String) JsonPath.read(receipt, "$.extracted.total")).isEqualTo("12.34");
        assertThat((String) JsonPath.read(receipt, "$.model")).isEqualTo("fake");
        assertThat((Integer) JsonPath.read(receipt, "$.latencyMs")).isGreaterThanOrEqualTo(0);

        // The user confirms (and could edit) the pre-filled values; nothing is saved automatically.
        mockMvc.perform(as(token, withJson(post("/api/v1/expenses"), """
                        {"categoryId":1,"vendor":"%s","amount":"12.34","expenseDate":"%s","receiptId":%d}"""
                        .formatted(FakeReceiptExtractor.VENDOR, LocalDate.now(), id))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.receiptId").value(id));
    }

    @Test
    void acceptsPdfAndJpeg() throws Exception {
        String token = registerUser();
        assertThat((String) JsonPath.read(awaitProcessed(token, upload(token, TestImages.pdf(), "r.pdf")), "$.status"))
                .isEqualTo("EXTRACTED");
        assertThat((String) JsonPath.read(awaitProcessed(token, upload(token, TestImages.jpeg(), "r.jpg")), "$.status"))
                .isEqualTo("EXTRACTED");
    }

    @Test
    void rejectsFilesThatAreNotImagesOrPdfsEvenWithAnImageName() throws Exception {
        String token = registerUser();

        mockMvc.perform(as(token, multipart("/api/v1/receipts").file(new MockMultipartFile("file", "evil.png",
                        "image/png", "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.file").value("Only JPEG, PNG or PDF receipts are supported"));
    }

    @Test
    void usersCannotSeeOrUseEachOthersReceipts() throws Exception {
        String alice = registerUser();
        String bob = registerUser();
        Long aliceReceipt = upload(alice, TestImages.png(), "r.png");
        awaitProcessed(alice, aliceReceipt);

        mockMvc.perform(as(bob, get("/api/v1/receipts/" + aliceReceipt))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, withJson(post("/api/v1/expenses"), """
                        {"categoryId":1,"vendor":"X","amount":"1.00","expenseDate":"2026-11-01","receiptId":%d}"""
                        .formatted(aliceReceipt))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.receiptId").value("Unknown receipt"));
    }

    @Test
    void uploadRequiresAuthentication() throws Exception {
        mockMvc.perform(multipart("/api/v1/receipts")
                        .file(new MockMultipartFile("file", "r.png", "image/png", TestImages.png())))
                .andExpect(status().isUnauthorized());
    }
}
