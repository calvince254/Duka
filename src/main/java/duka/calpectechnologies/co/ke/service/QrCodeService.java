package duka.calpectechnologies.co.ke.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.util.Matrix;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import java.awt.Color;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class QrCodeService {

    private static final int QR_CODE_SIZE = 100; // 100 pixels for ~10-15mm at 300 DPI
    private static final int QR_EXPORT_SIZE = 600; // high resolution for downloadable exports
    private static final float POINTS_PER_MM = 72f / 25.4f;
    private static final float LABEL_CELL_WIDTH_MM = 38f;
    private static final float LABEL_CELL_HEIGHT_MM = 17.3f;
    private static final float LABEL_QR_MM = 12f;
    private static final float LABEL_PRICE_PT = 6.8f;
    private static final float LABEL_PRICE_MIN_PT = 5.2f;
    private static final float LABEL_PRICE_GAP_MM = 0.8f;

    private static final Color INK = new Color(0x11, 0x11, 0x11);
    private static final Color CARD_BORDER = new Color(0xCC, 0xCC, 0xCC);
    private static final Color PILL_GRAY = new Color(0xF0, 0xF0, 0xF0);
    private static final Color PILL_SAGE = new Color(0xE5, 0xED, 0xDD);
    private static final Color MUTED = new Color(0x44, 0x44, 0x44);
    private static final Color CUT_LINE = new Color(0xC4, 0xC4, 0xC4);

    /**
     * Generate a single QR code image
     */
    public byte[] generateQrCode(String data) throws WriterException, IOException {
        BitMatrix bitMatrix = encode(data, QR_CODE_SIZE);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        MatrixToImageWriter.writeToStream(bitMatrix, "PNG", outputStream);

        return outputStream.toByteArray();
    }

    /**
     * Generate a JPEG QR code image (high quality so modules stay crisp)
     */
    public byte[] generateQrJpeg(String data) throws WriterException, IOException {
        BitMatrix bitMatrix = encode(data, QR_EXPORT_SIZE);
        BufferedImage image = MatrixToImageWriter.toBufferedImage(bitMatrix);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        try (ImageOutputStream imageOutput = ImageIO.createImageOutputStream(outputStream)) {
            writer.setOutput(imageOutput);
            ImageWriteParam params = writer.getDefaultWriteParam();
            if (params.canWriteCompressed()) {
                params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                params.setCompressionQuality(0.95f);
            }
            writer.write(null, new IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
        return outputStream.toByteArray();
    }

    /**
     * Generate a scalable SVG QR code
     */
    public String generateQrSvg(String data) throws WriterException {
        // Native module resolution keeps the vector file small; the viewBox scales it up
        BitMatrix bitMatrix = encode(data, 1);
        int size = bitMatrix.getWidth();

        StringBuilder svg = new StringBuilder();
        svg.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
                .append(size).append(' ').append(size)
                .append("\" width=\"").append(QR_EXPORT_SIZE).append("\" height=\"").append(QR_EXPORT_SIZE)
                .append("\" shape-rendering=\"crispEdges\">");
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>");
        svg.append("<path fill=\"#000000\" d=\"");
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (bitMatrix.get(x, y)) {
                    svg.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
                }
            }
        }
        svg.append("\"/></svg>");
        return svg.toString();
    }

    /**
     * Generate a BufferedImage of QR code
     */
    public BufferedImage generateQrCodeImage(String data, int size) throws WriterException {
        return MatrixToImageWriter.toBufferedImage(encode(data, size));
    }

    private BitMatrix encode(String data, int size) throws WriterException {
        QRCodeWriter qrCodeWriter = new QRCodeWriter();

        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 1);

        return qrCodeWriter.encode(data, BarcodeFormat.QR_CODE, size, size, hints);
    }

    /**
     * Generate a PDF sheet of tear-off labels. Each label is a bordered card with a
     * black stub, the QR code, the product name, variant pills and the platform brand.
     */
    public byte[] generatePrintSheet(List<ProductLabel> labels, boolean includeLabel, String brand)
            throws IOException, WriterException {
        try (PDDocument document = new PDDocument()) {
            // A4 page size
            float pageWidth = PDRectangle.A4.getWidth();
            float pageHeight = PDRectangle.A4.getHeight();

            float qrSize = LABEL_QR_MM * POINTS_PER_MM;
            float cellWidth = LABEL_CELL_WIDTH_MM * POINTS_PER_MM;
            float cellHeight = LABEL_CELL_HEIGHT_MM * POINTS_PER_MM;

            // Calculate grid
            float margin = 10 * POINTS_PER_MM; // 10mm margin
            float usableWidth = pageWidth - (margin * 2);
            float usableHeight = pageHeight - (margin * 2);

            int columnsPerPage = Math.max(1, (int) (usableWidth / cellWidth));
            int rowsPerPage = Math.max(1, (int) (usableHeight / cellHeight));
            int labelsPerPage = columnsPerPage * rowsPerPage;

            // Generate pages
            int totalLabels = labels.size();
            int pageCount = (int) Math.ceil((double) totalLabels / labelsPerPage);

            for (int page = 0; page < pageCount; page++) {
                PDPage pdPage = new PDPage(PDRectangle.A4);
                document.addPage(pdPage);

                try (PDPageContentStream contentStream = new PDPageContentStream(document, pdPage)) {
                    int startIndex = page * labelsPerPage;
                    int endIndex = Math.min(startIndex + labelsPerPage, totalLabels);
                    int usedRows = (int) Math.ceil((double) (endIndex - startIndex) / columnsPerPage);

                    float blockTop = pageHeight - margin;
                    float blockRight = margin + (columnsPerPage * cellWidth);

                    drawCutLines(contentStream, margin, blockRight, blockTop, cellHeight, usedRows);

                    for (int i = startIndex; i < endIndex; i++) {
                        ProductLabel label = labels.get(i);
                        int positionOnPage = i - startIndex;
                        int col = positionOnPage % columnsPerPage;
                        int row = positionOnPage / columnsPerPage;

                        float cellX = margin + (col * cellWidth);
                        float cellY = blockTop - ((row + 1) * cellHeight);

                        if (includeLabel) {
                            drawLabel(document, contentStream, label, brand,
                                    cellX, cellY, cellWidth, cellHeight, qrSize);
                        } else {
                            float qrX = cellX + ((cellWidth - qrSize) / 2);
                            float qrY = cellY + ((cellHeight - qrSize) / 2);
                            drawQr(document, contentStream, label.qrCodeValue(), qrX, qrY, qrSize);
                        }
                    }
                }
            }

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            document.save(outputStream);

            log.info("Generated QR print sheet with {} labels across {} pages", totalLabels, pageCount);
            return outputStream.toByteArray();
        }
    }

    private void drawCutLines(PDPageContentStream contentStream, float left, float right,
                              float blockTop, float cellHeight, int usedRows) throws IOException {
        contentStream.setStrokingColor(CUT_LINE);
        contentStream.setLineWidth(0.4f);
        contentStream.setLineDashPattern(new float[]{2.4f, 2.4f}, 0f);
        for (int rowLine = 1; rowLine < usedRows; rowLine++) {
            float y = blockTop - (rowLine * cellHeight);
            contentStream.moveTo(left, y);
            contentStream.lineTo(right, y);
        }
        contentStream.stroke();
        contentStream.setLineDashPattern(new float[]{}, 0f);
    }

    private void drawLabel(PDDocument document, PDPageContentStream cs, ProductLabel label, String brand,
                           float cellX, float cellY, float cellWidth, float cellHeight, float qrSize)
            throws IOException, WriterException {
        float inset = 0.5f * POINTS_PER_MM;
        float cardX = cellX + inset;
        float cardY = cellY + inset;
        float cardW = cellWidth - (inset * 2);
        float cardH = cellHeight - (inset * 2);
        float pad = 0.9f * POINTS_PER_MM;

        cs.setNonStrokingColor(Color.WHITE);
        roundedRect(cs, cardX, cardY, cardW, cardH, 3f);
        cs.fill();
        cs.setStrokingColor(CARD_BORDER);
        cs.setLineWidth(0.5f);
        roundedRect(cs, cardX, cardY, cardW, cardH, 3f);
        cs.stroke();

        float barW = 2.0f * POINTS_PER_MM;
        float barH = cardH - (pad * 2);
        cs.setNonStrokingColor(Color.BLACK);
        roundedRect(cs, cardX + pad, cardY + pad, barW, barH, barW / 2f);
        cs.fill();

        float qrGap = 1.0f * POINTS_PER_MM;
        float qrX = cardX + pad + barW + qrGap;
        float qrY = cardY + ((cardH - qrSize) / 2f);
        drawQr(document, cs, label.qrCodeValue(), qrX, qrY, qrSize);

        float textX = qrX + qrSize + qrGap;
        float textRight = cardX + cardW - pad;
        PDType1Font priceFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        String priceText = label.price() == null ? "" : label.price().trim();
        float priceSize = LABEL_PRICE_PT;
        if (!priceText.isEmpty()) {
            float textWidth = measure(priceFont, priceText, priceSize);
            float maxHeight = cardH - (pad * 2);
            while (priceSize > LABEL_PRICE_MIN_PT && textWidth > maxHeight) {
                priceSize -= 0.3f;
                textWidth = measure(priceFont, priceText, priceSize);
            }
            priceText = fitText(priceFont, priceText, priceSize, maxHeight);
            float glyphHeight = fontLineHeight(priceFont, priceSize);
            textRight -= glyphHeight + (LABEL_PRICE_GAP_MM * POINTS_PER_MM);
        }
        float textW = textRight - textX;

        PDType1Font nameFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        String name = label.name() == null ? "" : label.name().trim();
        float nameSize = 8.5f;
        while (nameSize > 6.5f && measure(nameFont, name, nameSize) > textW) {
            nameSize -= 0.4f;
        }
        float nameBaseline = cardY + cardH - (1.5f * POINTS_PER_MM) - nameSize;
        drawText(cs, nameFont, nameSize, textX, nameBaseline, fitText(nameFont, name, nameSize, textW), INK);

        PDType1Font pillFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        float pillSize = 3.9f;
        float pillH = 6.4f;
        float pillGap = 1.4f;
        float cursor = nameBaseline - 2.2f;
        String[] pills = splitDetail(label.detail());
        for (int index = 0; index < pills.length; index++) {
            String pillText = fitText(pillFont, pills[index], pillSize, textW - 9f);
            float pillW = measure(pillFont, pillText, pillSize) + 9f;
            float pillY = cursor - pillH;
            cs.setNonStrokingColor(pillBackground(index));
            roundedRect(cs, textX, pillY, pillW, pillH, pillH / 2f);
            cs.fill();
            drawText(cs, pillFont, pillSize, textX + 4.5f,
                    pillY + ((pillH - pillSize) / 2f) + 0.6f, pillText, pillForeground(index));
            cursor = pillY - pillGap;
        }

        if (!priceText.isEmpty()) {
            drawVerticalPrice(cs, priceFont, priceSize, priceText,
                    textRight + (LABEL_PRICE_GAP_MM * POINTS_PER_MM), cardY, cardH);
        }

        PDType1Font footerFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        drawText(cs, footerFont, 3.8f, textX, cardY + (1.35f * POINTS_PER_MM), "\u2022  " + brand, MUTED);
    }

    private void drawQr(PDDocument document, PDPageContentStream cs, String value,
                        float x, float y, float size) throws IOException, WriterException {
        // 8x supersampling keeps module edges crisp when printed
        BufferedImage qrImage = generateQrCodeImage(value, (int) (size * 8));
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(qrImage, "PNG", baos);
        PDImageXObject pdImage = PDImageXObject.createFromByteArray(document, baos.toByteArray(), "qr");
        cs.drawImage(pdImage, x, y, size, size);
    }

    private void roundedRect(PDPageContentStream cs, float x, float y, float w, float h, float radius)
            throws IOException {
        float r = Math.min(radius, Math.min(w, h) / 2f);
        float c = r * 0.5523f;
        cs.moveTo(x + r, y);
        cs.lineTo(x + w - r, y);
        cs.curveTo(x + w - r + c, y, x + w, y + r - c, x + w, y + r);
        cs.lineTo(x + w, y + h - r);
        cs.curveTo(x + w, y + h - r + c, x + w - r + c, y + h, x + w - r, y + h);
        cs.lineTo(x + r, y + h);
        cs.curveTo(x + r - c, y + h, x, y + h - r + c, x, y + h - r);
        cs.lineTo(x, y + r);
        cs.curveTo(x, y + r - c, x + r - c, y, x + r, y);
        cs.closePath();
    }

    private float fontLineHeight(PDType1Font font, float size) {
        var descriptor = font.getFontDescriptor();
        float ascent = Math.abs(descriptor.getAscent()) / 1000f;
        float descent = Math.abs(descriptor.getDescent()) / 1000f;
        return (ascent + descent) * size;
    }

    /**
     * Draws the price rotated 90 degrees on the right edge of the card, reading bottom to top.
     * {@code inkLeft} is the left boundary of the strip reserved for the rotated glyphs.
     */
    private void drawVerticalPrice(PDPageContentStream cs, PDType1Font font, float size,
                                   String text, float inkLeft, float cardY, float cardH) throws IOException {
        var descriptor = font.getFontDescriptor();
        float ascentDepth = Math.abs(descriptor.getAscent()) / 1000f * size;
        float descentDepth = Math.abs(descriptor.getDescent()) / 1000f * size;
        float baselineX = inkLeft + ascentDepth;
        float textWidth = measure(font, text, size);
        float startY = cardY + ((cardH - textWidth) / 2f);
        cs.beginText();
        cs.setFont(font, size);
        cs.setNonStrokingColor(INK);
        cs.setTextMatrix(Matrix.getRotateInstance((float) (Math.PI / 2), baselineX, startY));
        cs.showText(text);
        cs.endText();
    }

    private void drawText(PDPageContentStream cs, PDType1Font font, float size,
                          float x, float baseline, String value, Color color) throws IOException {
        if (value.isEmpty()) {
            return;
        }
        cs.beginText();
        cs.setFont(font, size);
        cs.setNonStrokingColor(color);
        cs.newLineAtOffset(x, baseline);
        cs.showText(value);
        cs.endText();
    }

    private float measure(PDType1Font font, String text, float size) throws IOException {
        return font.getStringWidth(text) / 1000f * size;
    }

    private String fitText(PDType1Font font, String text, float size, float maxWidth) throws IOException {
        if (measure(font, text, size) <= maxWidth) {
            return text;
        }
        String value = text;
        while (value.length() > 1 && measure(font, value + "...", size) > maxWidth) {
            value = value.substring(0, value.length() - 1);
        }
        return value + "...";
    }

    private String[] splitDetail(String detail) {
        if (detail == null || detail.isBlank()) {
            return new String[0];
        }
        List<String> parts = new ArrayList<>();
        for (String part : detail.split("/")) {
            String value = part.trim();
            if (!value.isEmpty()) {
                parts.add(value);
            }
        }
        // Labels are too small for more than three pills; extras are dropped.
        return parts.subList(0, Math.min(3, parts.size())).toArray(new String[0]);
    }

    private Color pillBackground(int index) {
        if (index == 0) {
            return INK;
        }
        return index % 2 == 1 ? PILL_GRAY : PILL_SAGE;
    }

    private Color pillForeground(int index) {
        return index == 0 ? Color.WHITE : INK;
    }

    public record ProductLabel(String qrCodeValue, String name, String detail, String price) {}
}
