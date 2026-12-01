package com.ledgerly.receipt;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

/** Renders the first page of a PDF receipt to PNG so a vision model can read it. */
public final class PdfRasterizer {

    static final float DPI = 150f;

    private PdfRasterizer() {
    }

    public static byte[] firstPageAsPng(byte[] pdf) {
        try (PDDocument document = Loader.loadPDF(pdf)) {
            if (document.getNumberOfPages() == 0) {
                throw new ReceiptExtractionException("The PDF has no pages");
            }
            BufferedImage image = new PDFRenderer(document).renderImageWithDPI(0, DPI);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new ReceiptExtractionException("Could not read the PDF", null, e);
        }
    }
}
