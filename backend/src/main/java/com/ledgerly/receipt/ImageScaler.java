package com.ledgerly.receipt;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Shrinks large receipt images before they go to a vision model. Vision models turn pixels into tokens:
 * a 2481×3508 scan alone overflowed a 4K-token context, so the model returned nothing. Capping the long
 * side keeps receipt text legible while bounding tokens and latency.
 */
public final class ImageScaler {

    private ImageScaler() {
    }

    /** Returns the image unchanged if it already fits, otherwise a scaled-down JPEG. */
    public static byte[] fitWithin(byte[] image, int maxDimension) {
        BufferedImage source;
        try {
            source = ImageIO.read(new ByteArrayInputStream(image));
        } catch (IOException e) {
            throw new ReceiptExtractionException("Could not read the image", null, e);
        }
        if (source == null) {
            throw new ReceiptExtractionException("Could not read the image");
        }
        int width = source.getWidth();
        int height = source.getHeight();
        int longest = Math.max(width, height);
        if (longest <= maxDimension) {
            return image;
        }
        double scale = (double) maxDimension / longest;
        int newWidth = Math.max(1, (int) Math.round(width * scale));
        int newHeight = Math.max(1, (int) Math.round(height * scale));

        BufferedImage scaled = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(source, 0, 0, newWidth, newHeight, java.awt.Color.WHITE, null);
        g.dispose();

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(scaled, "jpg", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new ReceiptExtractionException("Could not resize the image", null, e);
        }
    }
}
