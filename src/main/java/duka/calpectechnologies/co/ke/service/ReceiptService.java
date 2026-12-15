package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.SaleResponse;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
public class ReceiptService {
    
    private final SaleService saleService;
    private final EmailService emailService;
    private final TenantSettingsRepository tenantSettingsRepository;
    
    private static final float RECEIPT_WIDTH = 226f; // 80mm in points (approximately)
    private static final float MARGIN = 14f;
    private static final float CONTENT_WIDTH = RECEIPT_WIDTH - (MARGIN * 2);
    private static final float ITEM_BLOCK_HEIGHT = 32f;
    
    public ReceiptService(SaleService saleService,
                          EmailService emailService,
                          TenantSettingsRepository tenantSettingsRepository) {
        this.saleService = saleService;
        this.emailService = emailService;
        this.tenantSettingsRepository = tenantSettingsRepository;
    }
    
    /**
     * Generate receipt PDF for a sale
     */
    public byte[] generateReceiptPdf(Long saleId) {
        Long tenantId = TenantContext.getCurrentTenant();
        SaleResponse sale = saleService.getSaleById(saleId);
        TenantSettings settings = tenantSettingsRepository.findByTenantId(tenantId)
                .orElse(TenantSettings.builder().tenantId(tenantId).build());

        PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        PDType1Font italic = new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);

        List<duka.calpectechnologies.co.ke.dto.SaleLineItemResponse> lineItems =
                sale.getLineItems() != null ? sale.getLineItems() : List.of();
        boolean hasCustomer = hasText(sale.getCustomerName());
        boolean hasDiscount = sale.getDiscount() != null && sale.getDiscount().signum() > 0;
        boolean hasFooter = hasText(settings.getReceiptFooter());
        boolean hasTaxId = hasText(settings.getTaxId());
        String currency = hasText(settings.getCurrency()) ? settings.getCurrency() : "KES";

        float contentHeight = 12f;
        if (hasText(settings.getBusinessName())) contentHeight += 21f;
        if (hasText(settings.getBusinessAddress())) contentHeight += 13f;
        if (hasText(settings.getBusinessPhone())) contentHeight += 13f;
        if (hasText(settings.getReceiptHeader())) contentHeight += 15f;
        contentHeight += 22f;
        contentHeight += (2 + (hasCustomer ? 1 : 0)) * 15f + 20f;
        contentHeight += 16f;
        contentHeight += lineItems.size() * ITEM_BLOCK_HEIGHT + 18f;
        contentHeight += (2 + (hasDiscount ? 1 : 0)) * 14f + 6f + 20f + 10f + 16f + 16f + 16f;
        if (hasFooter) contentHeight += 12f;
        if (hasTaxId) contentHeight += 11f;
        float pageHeight = MARGIN + contentHeight + MARGIN + 6f;

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(new PDRectangle(RECEIPT_WIDTH, pageHeight));
            document.addPage(page);

            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                float rightEdge = RECEIPT_WIDTH - MARGIN;
                float y = pageHeight - MARGIN - 12f;

                // Header
                if (hasText(settings.getBusinessName())) {
                    drawCenteredText(stream, settings.getBusinessName(), y, 15f, bold);
                    y -= 21f;
                }
                if (hasText(settings.getBusinessAddress())) {
                    drawCenteredText(stream, settings.getBusinessAddress(), y, 8.5f, regular);
                    y -= 13f;
                }
                if (hasText(settings.getBusinessPhone())) {
                    drawCenteredText(stream, "Tel: " + settings.getBusinessPhone(), y, 8.5f, regular);
                    y -= 13f;
                }
                if (hasText(settings.getReceiptHeader())) {
                    drawCenteredText(stream, settings.getReceiptHeader(), y, 9f, italic);
                    y -= 15f;
                }

                y -= 6f;
                drawDashedRule(stream, y);
                y -= 16f;

                // Receipt info
                drawInfoRow(stream, "RECEIPT", sale.getReceiptNumber(), y, regular, bold, rightEdge);
                y -= 15f;
                String formattedDate = sale.getSaleTime()
                        .format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm", Locale.ENGLISH));
                drawInfoRow(stream, "DATE", formattedDate, y, regular, bold, rightEdge);
                y -= 15f;
                if (hasCustomer) {
                    drawInfoRow(stream, "CUSTOMER", sale.getCustomerName(), y, regular, bold, rightEdge);
                    y -= 15f;
                }

                y -= 4f;
                drawDashedRule(stream, y);
                y -= 16f;

                // Items header
                drawSpacedText(stream, "ITEM", MARGIN, y, 7f, bold, 0.7f);
                drawRightAlignedSpacedText(stream, "AMOUNT (" + currency + ")", rightEdge, y, 7f, bold, 0.7f);
                y -= 16f;

                // Line items
                for (var item : lineItems) {
                    String amountText = formatAmount(item.getSubtotal());
                    float amountWidth = textWidth(amountText, 9.5f, bold);
                    float nameMaxWidth = Math.max(40f, CONTENT_WIDTH - amountWidth - 8f);
                    drawText(stream, fitText(item.getProductName(), nameMaxWidth, 9.5f, bold), MARGIN, y, 9.5f, bold);
                    drawRightAlignedText(stream, amountText, rightEdge, y, 9.5f, bold);
                    y -= 12f;
                    String qtyLine = (item.getQuantity() != null ? item.getQuantity() : 0)
                            + " × " + formatAmount(item.getUnitPrice());
                    drawText(stream, qtyLine, MARGIN + 8f, y, 8f, regular);
                    y -= 20f;
                }

                y -= 2f;
                drawDashedRule(stream, y);
                y -= 16f;

                // Summary
                int itemCount = lineItems.stream()
                        .mapToInt(item -> item.getQuantity() != null ? item.getQuantity() : 0)
                        .sum();
                drawSummaryRow(stream, "Items", String.valueOf(itemCount), y, regular, rightEdge);
                y -= 14f;
                drawSummaryRow(stream, "Subtotal", formatAmount(sale.getSubtotal()), y, regular, rightEdge);
                y -= 14f;
                if (hasDiscount) {
                    drawSummaryRow(stream, "Discount", "-" + formatAmount(sale.getDiscount()), y, regular, rightEdge);
                    y -= 14f;
                }
                drawSummaryRow(stream, vatLabel(settings), formatAmount(sale.getTaxAmount()), y, regular, rightEdge);
                y -= 20f;

                drawThickRule(stream, y);
                y -= 20f;
                drawText(stream, "TOTAL", MARGIN, y, 13f, bold);
                drawRightAlignedText(stream, formatMoney(sale.getTotalAmount(), currency), rightEdge, y, 13f, bold);
                y -= 10f;
                drawThickRule(stream, y);
                y -= 16f;

                drawText(stream, "Paid by", MARGIN, y, 9f, regular);
                String payment = hasText(sale.getPaymentMethod()) ? sale.getPaymentMethod() : "-";
                drawRightAlignedText(stream, payment, rightEdge, y, 9f, regular);
                y -= 16f;

                drawDashedRule(stream, y);
                y -= 16f;

                // Footer
                if (hasFooter) {
                    drawCenteredText(stream, settings.getReceiptFooter(), y, 8.5f, regular);
                    y -= 12f;
                }
                if (hasTaxId) {
                    drawCenteredText(stream, "Tax ID: " + settings.getTaxId(), y, 7.5f, regular);
                }
            }

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.save(baos);
            return baos.toByteArray();

        } catch (IOException e) {
            throw new RuntimeException("Failed to generate receipt PDF", e);
        }
    }
    
    /**
     * Generate plain text receipt for thermal printers
     */
    public String generateThermalReceipt(Long saleId) {
        Long tenantId = TenantContext.getCurrentTenant();
        SaleResponse sale = saleService.getSaleById(saleId);
        TenantSettings settings = tenantSettingsRepository.findByTenantId(tenantId)
                .orElse(TenantSettings.builder().tenantId(tenantId).build());
        
        StringBuilder sb = new StringBuilder();
        int width = 32; // Characters for 58mm printer
        
        // Header
        if (settings.getBusinessName() != null) {
            sb.append(center(settings.getBusinessName(), width)).append("\n");
        }
        if (settings.getBusinessAddress() != null) {
            sb.append(center(settings.getBusinessAddress(), width)).append("\n");
        }
        if (settings.getBusinessPhone() != null) {
            sb.append(center("Tel: " + settings.getBusinessPhone(), width)).append("\n");
        }
        if (settings.getReceiptHeader() != null) {
            sb.append(center(settings.getReceiptHeader(), width)).append("\n");
        }
        
        sb.append(repeat("-", width)).append("\n");
        
        // Receipt info
        sb.append("Receipt: ").append(sale.getReceiptNumber()).append("\n");
        sb.append("Date: ").append(sale.getSaleTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))).append("\n");
        if (sale.getCustomerName() != null) {
            sb.append("Customer: ").append(sale.getCustomerName()).append("\n");
        }
        
        sb.append(repeat("-", width)).append("\n");
        
        // Line items
        for (var item : sale.getLineItems()) {
            String name = truncate(item.getProductName(), width - 10);
            String amount = formatCurrency(item.getSubtotal(), settings.getCurrency());
            sb.append(padRight(name, width - amount.length())).append(amount).append("\n");
            sb.append("  ").append(item.getQuantity()).append(" x ").append(formatCurrency(item.getUnitPrice(), settings.getCurrency())).append("\n");
        }
        
        sb.append(repeat("-", width)).append("\n");
        
        // Totals
        sb.append(leftRight("Subtotal:", formatCurrency(sale.getSubtotal(), settings.getCurrency()), width)).append("\n");
        sb.append(leftRight("Tax:", formatCurrency(sale.getTaxAmount(), settings.getCurrency()), width)).append("\n");
        if (sale.getDiscount() != null && sale.getDiscount().signum() > 0) {
            sb.append(leftRight("Discount:", "-" + formatCurrency(sale.getDiscount(), settings.getCurrency()), width)).append("\n");
        }
        sb.append(leftRight("TOTAL:", formatCurrency(sale.getTotalAmount(), settings.getCurrency()), width)).append("\n");
        sb.append("Payment: ").append(sale.getPaymentMethod()).append("\n");
        
        sb.append(repeat("-", width)).append("\n");
        
        // Footer
        if (settings.getReceiptFooter() != null) {
            sb.append(center(settings.getReceiptFooter(), width)).append("\n");
        }
        sb.append(center("Thank you!", width)).append("\n");
        if (settings.getTaxId() != null) {
            sb.append(center("Tax ID: " + settings.getTaxId(), width)).append("\n");
        }
        
        // Cut command for thermal printers
        sb.append("\n\n\n"); // Feed
        sb.append("\u001B\u0069"); // ESC/POS cut command
        
        return sb.toString();
    }
    
    /**
     * Email receipt to customer
     */
    public void emailReceipt(Long saleId, String emailAddress) {
        Long tenantId = TenantContext.getCurrentTenant();
        SaleResponse sale = saleService.getSaleById(saleId);
        TenantSettings settings = tenantSettingsRepository.findByTenantId(tenantId)
                .orElse(TenantSettings.builder().tenantId(tenantId).build());
        byte[] pdfReceipt = generateReceiptPdf(saleId);

        emailService.sendReceiptEmail(emailAddress,
                sale.getCustomerName() != null ? sale.getCustomerName() : "Customer",
                sale.getReceiptNumber(),
                sale.getSaleTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),
                formatCurrency(sale.getTotalAmount(), settings.getCurrency()),
                settings.getBusinessName(),
                pdfReceipt, "receipt.pdf");
    }
    
    // PDF Helper methods
    private void drawText(PDPageContentStream stream, String text, float x, float y, float fontSize, PDType1Font font) throws IOException {
        stream.beginText();
        stream.setFont(font, fontSize);
        stream.newLineAtOffset(x, y);
        stream.showText(text != null ? text : "");
        stream.endText();
    }

    private float textWidth(String text, float fontSize, PDType1Font font) throws IOException {
        if (text == null || text.isEmpty()) return 0f;
        return font.getStringWidth(text) / 1000f * fontSize;
    }

    private void drawCenteredText(PDPageContentStream stream, String text, float y, float fontSize, PDType1Font font) throws IOException {
        if (text == null) return;
        drawText(stream, text, (RECEIPT_WIDTH - textWidth(text, fontSize, font)) / 2f, y, fontSize, font);
    }

    private void drawRightAlignedText(PDPageContentStream stream, String text, float rightX, float y, float fontSize, PDType1Font font) throws IOException {
        if (text == null) return;
        drawText(stream, text, rightX - textWidth(text, fontSize, font), y, fontSize, font);
    }

    private void drawSpacedText(PDPageContentStream stream, String text, float x, float y, float fontSize, PDType1Font font, float tracking) throws IOException {
        if (text == null || text.isEmpty()) return;
        float cursor = x;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            drawText(stream, ch, cursor, y, fontSize, font);
            cursor += textWidth(ch, fontSize, font) + tracking;
        }
    }

    private void drawRightAlignedSpacedText(PDPageContentStream stream, String text, float rightX, float y, float fontSize, PDType1Font font, float tracking) throws IOException {
        if (text == null || text.isEmpty()) return;
        float width = spacedTextWidth(text, fontSize, font, tracking);
        drawSpacedText(stream, text, rightX - width, y, fontSize, font, tracking);
    }

    private float spacedTextWidth(String text, float fontSize, PDType1Font font, float tracking) throws IOException {
        if (text == null || text.isEmpty()) return 0f;
        float total = 0f;
        for (int i = 0; i < text.length(); i++) {
            total += textWidth(String.valueOf(text.charAt(i)), fontSize, font) + tracking;
        }
        return total - tracking;
    }

    private void drawInfoRow(PDPageContentStream stream, String label, String value, float y, PDType1Font regular, PDType1Font bold, float rightEdge) throws IOException {
        drawSpacedText(stream, label, MARGIN, y, 7f, bold, 0.7f);
        drawRightAlignedText(stream, value != null ? value : "", rightEdge, y, 8.5f, bold);
    }

    private void drawSummaryRow(PDPageContentStream stream, String label, String value, float y, PDType1Font regular, float rightEdge) throws IOException {
        drawText(stream, label, MARGIN, y, 9f, regular);
        drawRightAlignedText(stream, value, rightEdge, y, 9f, regular);
    }

    private void drawDashedRule(PDPageContentStream stream, float y) throws IOException {
        stream.setLineWidth(0.6f);
        stream.setLineDashPattern(new float[]{2.5f, 2.5f}, 0f);
        stream.moveTo(MARGIN, y);
        stream.lineTo(RECEIPT_WIDTH - MARGIN, y);
        stream.stroke();
        stream.setLineDashPattern(new float[]{}, 0f);
    }

    private void drawThickRule(PDPageContentStream stream, float y) throws IOException {
        stream.setLineWidth(1.1f);
        stream.setLineDashPattern(new float[]{}, 0f);
        stream.moveTo(MARGIN, y);
        stream.lineTo(RECEIPT_WIDTH - MARGIN, y);
        stream.stroke();
    }

    private String fitText(String text, float maxWidth, float fontSize, PDType1Font font) throws IOException {
        if (text == null) return "";
        if (textWidth(text, fontSize, font) <= maxWidth) return text;
        String suffix = "..";
        String fitted = text;
        while (!fitted.isEmpty() && textWidth(fitted + suffix, fontSize, font) > maxWidth) {
            fitted = fitted.substring(0, fitted.length() - 1);
        }
        return fitted + suffix;
    }

    private String vatLabel(TenantSettings settings) {
        BigDecimal rate = settings.getTaxRate();
        if (rate == null || rate.signum() <= 0) {
            return "Tax";
        }
        BigDecimal percentage = rate.compareTo(BigDecimal.ONE) <= 0
                ? rate.multiply(BigDecimal.valueOf(100))
                : rate;
        return "VAT " + percentage.stripTrailingZeros().toPlainString() + "% incl.";
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String formatAmount(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        return String.format(Locale.US, "%,.2f", value.setScale(2, RoundingMode.HALF_UP));
    }

    private String formatMoney(BigDecimal amount, String currency) {
        String code = hasText(currency) ? currency : "KES";
        return code + " " + formatAmount(amount);
    }

    // Text formatting helpers
    private String formatCurrency(BigDecimal amount, String currency) {
        if (amount == null) return "0.00";
        return (currency != null ? currency : "KES") + " " + amount.setScale(2, java.math.RoundingMode.HALF_UP);
    }
    
    private String center(String text, int width) {
        if (text == null) return repeat(" ", width);
        if (text.length() >= width) return text.substring(0, width);
        int padding = (width - text.length()) / 2;
        return repeat(" ", padding) + text + repeat(" ", width - padding - text.length());
    }
    
    private String padRight(String text, int length) {
        if (text.length() >= length) return text.substring(0, length);
        return text + repeat(" ", length - text.length());
    }
    
    private String leftRight(String left, String right, int width) {
        int padding = width - left.length() - right.length();
        return left + repeat(" ", Math.max(1, padding)) + right;
    }
    
    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        if (text.length() <= maxLength) return text;
        return text.substring(0, maxLength - 2) + "..";
    }
    
    private String repeat(String s, int times) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < times; i++) sb.append(s);
        return sb.toString();
    }
}
