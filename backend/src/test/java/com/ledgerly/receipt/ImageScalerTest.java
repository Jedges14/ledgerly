package com.ledgerly.receipt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageScalerTest {

    private static BufferedImage decode(byte[] bytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }

    @Test
    void largeImageIsScaledSoLongestSideFitsKeepingAspectRatio() throws IOException {
        byte[] scaled = ImageScaler.fitWithin(TestImages.image("png", 2481, 3508), 1600);

        BufferedImage result = decode(scaled);
        assertThat(result.getHeight()).isEqualTo(1600);
        assertThat(result.getWidth()).isEqualTo(1132); // 2481 * 1600 / 3508 = 1131.6
        assertThat(ContentSniffer.detect(scaled)).contains(ContentSniffer.JPEG);
    }

    @Test
    void wideImagesAreLimitedByWidth() throws IOException {
        BufferedImage result = decode(ImageScaler.fitWithin(TestImages.image("jpg", 3000, 1000), 1500));

        assertThat(result.getWidth()).isEqualTo(1500);
        assertThat(result.getHeight()).isEqualTo(500);
    }

    @Test
    void smallImageIsReturnedUnchanged() {
        byte[] original = TestImages.png();

        assertThat(ImageScaler.fitWithin(original, 1600)).isSameAs(original);
    }

    @Test
    void unreadableImageFailsWithAReason() {
        assertThatThrownBy(() -> ImageScaler.fitWithin(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}, 1600))
                .isInstanceOf(ReceiptExtractionException.class)
                .hasMessageContaining("image");
    }
}
