package com.ledgerly.receipt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** ContentSniffer, PdfRasterizer and LocalFileStorageService. */
class FileHandlingTest {

    @Test
    void detectsTypesFromContentNotName() {
        assertThat(ContentSniffer.detect(TestImages.png())).contains(ContentSniffer.PNG);
        assertThat(ContentSniffer.detect(TestImages.jpeg())).contains(ContentSniffer.JPEG);
        assertThat(ContentSniffer.detect(TestImages.pdf())).contains(ContentSniffer.PDF);
    }

    @Test
    void rejectsOtherContent() {
        assertThat(ContentSniffer.detect("<html><script>alert(1)</script>".getBytes(StandardCharsets.UTF_8)))
                .isEmpty();
        assertThat(ContentSniffer.detect(new byte[] {(byte) 0xFF})).isEmpty();
        assertThat(ContentSniffer.detect(new byte[0])).isEmpty();
        assertThat(ContentSniffer.detect(null)).isEmpty();
    }

    @Test
    void mapsTypesToExtensions() {
        assertThat(ContentSniffer.extension(ContentSniffer.JPEG)).isEqualTo("jpg");
        assertThat(ContentSniffer.extension(ContentSniffer.PNG)).isEqualTo("png");
        assertThat(ContentSniffer.extension(ContentSniffer.PDF)).isEqualTo("pdf");
        assertThatThrownBy(() -> ContentSniffer.extension("text/html")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rendersFirstPdfPageAsPng() {
        byte[] png = PdfRasterizer.firstPageAsPng(TestImages.pdf());

        assertThat(ContentSniffer.detect(png)).contains(ContentSniffer.PNG);
    }

    @Test
    void corruptPdfFailsWithAReason() {
        assertThatThrownBy(() -> PdfRasterizer.firstPageAsPng("%PDF-garbage".getBytes(StandardCharsets.US_ASCII)))
                .isInstanceOf(ReceiptExtractionException.class)
                .hasMessage("Could not read the PDF");
    }

    private static ReceiptProperties props(Path dir) {
        return new ReceiptProperties("fake", dir.toString(), 50,
                new ReceiptProperties.Ollama("http://x", "m", Duration.ofSeconds(1), 0, Duration.ZERO, false, 1600, 8192));
    }

    @Test
    void storesAndLoadsFilesUnderServerGeneratedKeys(@TempDir Path dir) {
        LocalFileStorageService storage = new LocalFileStorageService(props(dir));

        String key = storage.store(7L, new byte[] {1, 2, 3}, "png");

        assertThat(key).startsWith("7/").endsWith(".png");
        assertThat(storage.load(key)).containsExactly(1, 2, 3);
        assertThat(dir.resolve(key)).exists();
    }

    @Test
    void refusesKeysThatEscapeTheStorageDirectory(@TempDir Path dir) {
        LocalFileStorageService storage = new LocalFileStorageService(props(dir));

        assertThatThrownBy(() -> storage.load("../../etc/passwd")).isInstanceOf(IllegalArgumentException.class);
    }
}
