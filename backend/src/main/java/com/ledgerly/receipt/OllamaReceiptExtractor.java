package com.ledgerly.receipt;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls a local open-weight vision model through Ollama's /api/chat with a JSON schema for structured
 * output, temperature 0, a timeout and retries with exponential backoff. Free to run; no hosted API.
 */
@Component
@ConditionalOnProperty(name = "ledgerly.receipts.extractor", havingValue = "ollama")
public class OllamaReceiptExtractor implements ReceiptExtractor {

    static final String PROMPT = """
            You are reading a photo or scan of a shop receipt. Extract:
            - vendor: the store or company name printed on the receipt (usually at the top)
            - date: the purchase date, formatted YYYY-MM-DD
            - total: the final amount paid including tax, digits with '.' as decimal separator, no currency symbol
            - currency: the ISO 4217 code (e.g. USD, MYR, EUR) if you can tell, otherwise null
            - confidence: a number from 0 to 1 for how sure you are that vendor, date and total are all correct
            Answer with JSON only.""";

    /** JSON schema passed as Ollama's "format" so the model must answer in this shape. */
    static final Map<String, Object> SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "vendor", Map.of("type", "string"),
                    "date", Map.of("type", "string"),
                    "total", Map.of("type", "string"),
                    "currency", Map.of("type", List.of("string", "null")),
                    "confidence", Map.of("type", "number")),
            "required", List.of("vendor", "date", "total", "confidence"));

    private static final Logger log = LoggerFactory.getLogger(OllamaReceiptExtractor.class);

    private final RestClient restClient;
    private final ReceiptProperties.Ollama config;
    private final Clock clock;

    /**
     * Builds its own RestClient: Spring Boot 4 only auto-configures {@code RestClient.Builder} when the
     * separate restclient starter is present, and this adapter needs nothing beyond a base URL and timeouts.
     */
    @org.springframework.beans.factory.annotation.Autowired
    public OllamaReceiptExtractor(ReceiptProperties properties, Clock clock) {
        this(RestClient.builder().baseUrl(properties.ollama().baseUrl())
                .requestFactory(requestFactory(properties.ollama()))
                .build(), properties.ollama(), clock);
    }

    /** For tests: use a prepared RestClient (e.g. bound to MockRestServiceServer). */
    OllamaReceiptExtractor(RestClient restClient, ReceiptProperties.Ollama config, Clock clock) {
        this.restClient = restClient;
        this.config = config;
        this.clock = clock;
    }

    private static JdkClientHttpRequestFactory requestFactory(ReceiptProperties.Ollama config) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(5)).build());
        factory.setReadTimeout(config.timeout());
        return factory;
    }

    @Override
    public Result extract(byte[] image, String contentType) {
        byte[] raster = ContentSniffer.PDF.equals(contentType) ? PdfRasterizer.firstPageAsPng(image) : image;
        byte[] png = ImageScaler.fitWithin(raster, config.maxImageDimension());
        Map<String, Object> body = Map.of(
                "model", config.model(),
                "stream", false,
                // Reasoning ("thinking") models spend minutes on hidden reasoning before a short JSON answer;
                // for structured extraction it is off by default (configurable).
                "think", config.think(),
                "format", SCHEMA,
                "options", Map.of("temperature", 0, "num_ctx", config.contextLength()),
                "messages", List.of(Map.of(
                        "role", "user",
                        "content", PROMPT,
                        "images", List.of(Base64.getEncoder().encodeToString(png)))));

        ChatResponse response = callWithRetries(body);
        String content = response == null || response.message() == null ? null : response.message().content();
        if (content == null || content.isBlank()) {
            throw new ReceiptExtractionException("The model returned an empty answer");
        }
        return new Result(ReceiptJsonParser.parse(content, LocalDate.now(clock)), content);
    }

    private ChatResponse callWithRetries(Map<String, Object> body) {
        RestClientException last = null;
        for (int attempt = 0; attempt <= config.maxRetries(); attempt++) {
            if (attempt > 0) {
                sleep(config.retryBackoff().toMillis() * (1L << (attempt - 1)));
            }
            try {
                return restClient.post().uri("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(ChatResponse.class);
            } catch (HttpClientErrorException e) {
                // 4xx (e.g. model not pulled) won't fix itself on retry.
                throw new ReceiptExtractionException("Model request rejected (" + e.getStatusCode().value() + ")",
                        null, e);
            } catch (RestClientException e) {
                last = e;
                log.warn("Ollama call failed (attempt {} of {}): {}", attempt + 1, config.maxRetries() + 1,
                        e.getMessage());
            }
        }
        throw new ReceiptExtractionException("The model did not respond", null, last);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ReceiptExtractionException("Interrupted while waiting to retry");
        }
    }

    @Override
    public String modelName() {
        return "ollama:" + config.model();
    }

    record ChatResponse(Message message) {
    }

    record Message(String role, String content) {
    }
}
