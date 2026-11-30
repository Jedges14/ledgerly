package com.ledgerly.receipt;

import static org.assertj.core.api.Assertions.assertThat;

import com.ledgerly.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Boots the whole app with RECEIPT_EXTRACTOR=ollama to prove the real adapter wires up (no model is
 * called: extraction only happens on upload). Guards against startup-only bugs that unit tests miss.
 */
@SpringBootTest(properties = "ledgerly.receipts.extractor=ollama")
@Import(TestcontainersConfiguration.class)
class OllamaWiringTest {

    @Autowired
    private ReceiptExtractor extractor;

    @Test
    void ollamaExtractorIsSelectedWhenConfigured() {
        assertThat(extractor).isInstanceOf(OllamaReceiptExtractor.class);
        assertThat(extractor.modelName()).isEqualTo("ollama:qwen3-vl:4b");
    }
}
