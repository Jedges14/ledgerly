package com.ledgerly.receipt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** The Ollama adapter against a mocked HTTP server: no real model is ever called in tests. */
class OllamaReceiptExtractorTest {

    private static final String URL = "http://ollama.test/api/chat";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T12:00:00Z"), ZoneOffset.UTC);

    private MockRestServiceServer server;
    private OllamaReceiptExtractor extractor;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://ollama.test");
        server = MockRestServiceServer.bindTo(builder).build();
        ReceiptProperties.Ollama config =
                new ReceiptProperties.Ollama("http://ollama.test", "qwen3-vl:4b", Duration.ofSeconds(5), 2,
                        Duration.ofMillis(1), false, 1600, 8192);
        extractor = new OllamaReceiptExtractor(builder.build(), config, CLOCK);
    }

    private static String chatResponse(String content) {
        return "{\"model\":\"qwen3-vl:4b\",\"message\":{\"role\":\"assistant\",\"content\":"
                + tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(content)
                + "},\"done\":true}";
    }

    private static final String GOOD = """
            {"vendor":"STARBUCKS","date":"2026-03-14","total":"4.95","currency":"USD","confidence":0.9}""";

    @Test
    void sendsImageSchemaAndDeterministicOptions() {
        byte[] png = TestImages.png();
        server.expect(once(), requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.model").value("qwen3-vl:4b"))
                .andExpect(jsonPath("$.stream").value(false))
                .andExpect(jsonPath("$.think").value(false))
                .andExpect(jsonPath("$.options.temperature").value(0))
                .andExpect(jsonPath("$.options.num_ctx").value(8192))
                .andExpect(jsonPath("$.format.required", Matchers.hasItems("vendor", "date", "total")))
                .andExpect(jsonPath("$.messages[0].role").value("user"))
                .andExpect(jsonPath("$.messages[0].images[0]").value(Base64.getEncoder().encodeToString(png)))
                .andRespond(withSuccess(chatResponse(GOOD), MediaType.APPLICATION_JSON));

        ReceiptExtractor.Result result = extractor.extract(png, ContentSniffer.PNG);

        assertThat(result.receipt().vendor()).isEqualTo("STARBUCKS");
        assertThat(result.receipt().date()).isEqualTo(LocalDate.of(2026, 3, 14));
        assertThat(result.receipt().total()).isEqualByComparingTo("4.95");
        assertThat(result.rawOutput()).isEqualTo(GOOD);
        assertThat(extractor.modelName()).isEqualTo("ollama:qwen3-vl:4b");
        server.verify();
    }

    @Test
    void rendersPdfToAnImageBeforeSending() {
        // A letter page at 150 DPI is 1275x1650, so it is also scaled to fit 1600 px and sent as JPEG.
        server.expect(once(), requestTo(URL))
                .andExpect(jsonPath("$.messages[0].images[0]", Matchers.startsWith("/9j/"))) // JPEG base64
                .andRespond(withSuccess(chatResponse(GOOD), MediaType.APPLICATION_JSON));

        extractor.extract(TestImages.pdf(), ContentSniffer.PDF);

        server.verify();
    }

    @Test
    void downscalesLargeImagesBeforeSending() {
        server.expect(once(), requestTo(URL))
                .andExpect(jsonPath("$.messages[0].images[0]", Matchers.startsWith("/9j/"))) // JPEG base64
                .andRespond(withSuccess(chatResponse(GOOD), MediaType.APPLICATION_JSON));

        extractor.extract(TestImages.image("png", 2400, 3400), ContentSniffer.PNG);

        server.verify();
    }

    @Test
    void retriesServerErrorsThenSucceeds() {
        server.expect(times(2), requestTo(URL)).andRespond(withServerError());
        server.expect(once(), requestTo(URL)).andRespond(withSuccess(chatResponse(GOOD), MediaType.APPLICATION_JSON));

        assertThat(extractor.extract(TestImages.png(), ContentSniffer.PNG).receipt().vendor()).isEqualTo("STARBUCKS");
        server.verify();
    }

    @Test
    void givesUpAfterMaxRetries() {
        server.expect(times(3), requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> extractor.extract(TestImages.png(), ContentSniffer.PNG))
                .isInstanceOf(ReceiptExtractionException.class)
                .hasMessage("The model did not respond");
        server.verify();
    }

    @Test
    void doesNotRetryClientErrors() {
        server.expect(once(), requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> extractor.extract(TestImages.png(), ContentSniffer.PNG))
                .isInstanceOf(ReceiptExtractionException.class)
                .hasMessageContaining("404");
        server.verify();
    }

    @Test
    void invalidModelAnswerFailsWithoutRetryAndKeepsRawOutput() {
        server.expect(once(), requestTo(URL))
                .andRespond(withSuccess(chatResponse("{\"vendor\":\"X\"}"), MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> extractor.extract(TestImages.png(), ContentSniffer.PNG))
                .isInstanceOfSatisfying(ReceiptExtractionException.class,
                        e -> assertThat(e.getRawOutput()).isEqualTo("{\"vendor\":\"X\"}"));
        server.verify();
    }

    @Test
    void emptyAnswerFails() {
        server.expect(once(), requestTo(URL))
                .andRespond(withSuccess("{\"message\":{\"role\":\"assistant\",\"content\":\"\"}}",
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> extractor.extract(TestImages.png(), ContentSniffer.PNG))
                .hasMessage("The model returned an empty answer");
    }
}
