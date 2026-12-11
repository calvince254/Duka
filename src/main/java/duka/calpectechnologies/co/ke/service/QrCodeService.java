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
    private static final float CELL_PADDING = 1.5f * POINTS_PER_MM;
    private static final float QR_SIZE_MM = 10f; // QR code size inside a landscape label
    private static final float LABEL_CELL_WIDTH_MM = 38f; // landscape label: 2x old width
    private static final float LABEL_CELL_HEIGHT_MM = 12f; // landscape label: half old height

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
     * Generate a PDF sheet with QR codes for multiple products
     */
    public byte[] generatePrintSheet(List<ProductLabel> labels, boolean includeLabel) throws IOException, WriterException {
        try (PDDocument document = new PDDocument()) {
            // A4 page size
            float pageWidth = PDRectangle.A4.getWidth();
            float pageHeight = PDRectangle.A4.getHeight();
            
            // Landscape label cells: QR on the left, text on the right
            float qrSizePoints = QR_SIZE_MM * POINTS_PER_MM;
            float cellWidth = LABEL_CELL_WIDTH_MM * POINTS_PER_MM;
            float cellHeight = LABEL_CELL_HEIGHT_MM * POINTS_PER_MM;
            
            // Calculate grid
            float margin = 10 * POINTS_PER_MM; // 10mm margin
            float usableWidth = pageWidth - (margin * 2);
            float usableHeight = pageHeight - (margin * 2);
            
            int columnsPerPage = (int) (usableWidth / cellWidth);
            int rowsPerPage = (int) (usableHeight / cellHeight);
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

                    // Tear-off grid: continuous lines between label cells
                    float blockTop = pageHeight - margin;
                    float blockBottom = blockTop - (usedRows * cellHeight);
                    float blockRight = margin + (columnsPerPage * cellWidth);

                    contentStream.setStrokingColor(Color.GRAY);
                    contentStream.setLineWidth(0.6f);
                    for (int colLine = 0; colLine <= columnsPerPage; colLine++) {
                        float lineX = margin + (colLine * cellWidth);
                        contentStream.moveTo(lineX, blockBottom);
                        contentStream.lineTo(lineX, blockTop);
                    }
                    for (int rowLine = 0; rowLine <= usedRows; rowLine++) {
                        float lineY = blockTop - (rowLine * cellHeight);
                        contentStream.moveTo(margin, lineY);
                        contentStream.lineTo(blockRight, lineY);
                    }
                    contentStream.stroke();

                    for (int i = startIndex; i < endIndex; i++) {
                        ProductLabel label = labels.get(i);
                        int positionOnPage = i - startIndex;
                        int col = positionOnPage % columnsPerPage;
                        int row = positionOnPage / columnsPerPage;

                        float cellX = margin + (col * cellWidth);
                        float cellY = pageHeight - margin - ((row + 1) * cellHeight);
                        float qrX = includeLabel
                                ? cellX + CELL_PADDING
                                : cellX + ((cellWidth - qrSizePoints) / 2);
                        float qrY = cellY + ((cellHeight - qrSizePoints) / 2);

                        // Generate and draw QR code (8x supersampling keeps module edges crisp when printed)
                        BufferedImage qrImage = generateQrCodeImage(label.qrCodeValue(), (int) (qrSizePoints * 8));
                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        ImageIO.write(qrImage, "PNG", baos);
                        PDImageXObject pdImage = PDImageXObject.createFromByteArray(document, baos.toByteArray(), "qr");

                        contentStream.drawImage(pdImage, qrX, qrY, qrSizePoints, qrSizePoints);

                        // Draw name and code to the right of the QR
                        if (includeLabel) {
                            float textX = qrX + qrSizePoints + CELL_PADDING;
                            float nameBaseline = cellY + cellHeight - CELL_PADDING - 6;
                            float codeBaseline = cellY + CELL_PADDING + 1.5f;

                            contentStream.beginText();
                            contentStream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 6);
                            contentStream.newLineAtOffset(textX, nameBaseline);
                            contentStream.showText(truncate(label.name(), 22));
                            contentStream.endText();

                            contentStream.beginText();
                            contentStream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 5);
                            contentStream.newLineAtOffset(textX, codeBaseline);
                            contentStream.showText(truncate(label.category(), 28));
                            contentStream.endText();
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

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() > maxLength ? value.substring(0, maxLength - 3) + "..." : value;
    }

    public record ProductLabel(String qrCodeValue, String name, String category) {}
}
