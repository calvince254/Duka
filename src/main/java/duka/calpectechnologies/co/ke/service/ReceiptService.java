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
import java.time.format.DateTimeFormatter;

@Service
public class ReceiptService {
    
    private final SaleService saleService;
    private final EmailService emailService;
    private final TenantSettingsRepository tenantSettingsRepository;
    
    private static final float RECEIPT_WIDTH = 226f; // 80mm in points (approximately)
    private static final float MARGIN = 10f;
    private static final float LINE_HEIGHT = 12f;
    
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
        
        try (PDDocument document = new PDDocument()) {
            // Calculate height based on content
            boolean hasDiscount = sale.getDiscount() != null && sale.getDiscount().signum() > 0;
            int lineCount = 15 + sale.getLineItems().size() * 2 + (hasDiscount ? 1 : 0);
            float pageHeight = lineCount * LINE_HEIGHT + 100;
            
            PDPage page = new PDPage(new PDRectangle(RECEIPT_WIDTH, pageHeight));
            document.addPage(page);
            
            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                float y = pageHeight - MARGIN;
                
                // Header
                if (settings.getBusinessName() != null) {
                    y = drawCenteredText(contentStream, settings.getBusinessName(), y, 12);
                }
                if (settings.getBusinessAddress() != null) {
                    y = drawCenteredText(contentStream, settings.getBusinessAddress(), y, 8);
                }
                if (settings.getBusinessPhone() != null) {
                    y = drawCenteredText(contentStream, "Tel: " + settings.getBusinessPhone(), y, 8);
                }
                if (settings.getReceiptHeader() != null) {
                    y = drawCenteredText(contentStream, settings.getReceiptHeader(), y, 8);
                }
                
                y -= LINE_HEIGHT;
                y = drawDashedLine(contentStream, y);
                
                // Receipt info
                y = drawText(contentStream, "Receipt: " + sale.getReceiptNumber(), MARGIN, y, 8);
                y = drawText(contentStream, "Date: " + sale.getSaleTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")), MARGIN, y, 8);
                if (sale.getCustomerName() != null) {
                    y = drawText(contentStream, "Customer: " + sale.getCustomerName(), MARGIN, y, 8);
                }
                
                y -= LINE_HEIGHT / 2;
                y = drawDashedLine(contentStream, y);
                
                // Items header
                y = drawText(contentStream, "Item", MARGIN, y, 8);
                drawText(contentStream, "Amt", RECEIPT_WIDTH - MARGIN - 40, y + LINE_HEIGHT, 8);
                y -= LINE_HEIGHT / 2;
                
                // Line items
                for (var item : sale.getLineItems()) {
                    y = drawText(contentStream, item.getProductName(), MARGIN, y, 8);
                    String qtyPrice = item.getQuantity() + " x " + formatCurrency(item.getUnitPrice(), settings.getCurrency());
                    y = drawText(contentStream, qtyPrice, MARGIN + 10, y, 7);
                    drawText(contentStream, formatCurrency(item.getSubtotal(), settings.getCurrency()), RECEIPT_WIDTH - MARGIN - 40, y + LINE_HEIGHT, 8);
                }
                
                y -= LINE_HEIGHT / 2;
                y = drawDashedLine(contentStream, y);
                
                // Totals
                y = drawText(contentStream, "Subtotal:", MARGIN, y, 8);
                drawText(contentStream, formatCurrency(sale.getSubtotal(), settings.getCurrency()), RECEIPT_WIDTH - MARGIN - 40, y + LINE_HEIGHT, 8);
                
                y = drawText(contentStream, "Tax:", MARGIN, y, 8);
                drawText(contentStream, formatCurrency(sale.getTaxAmount(), settings.getCurrency()), RECEIPT_WIDTH - MARGIN - 40, y + LINE_HEIGHT, 8);
                
                if (hasDiscount) {
                    y = drawText(contentStream, "Discount:", MARGIN, y, 8);
                    drawText(contentStream, "-" + formatCurrency(sale.getDiscount(), settings.getCurrency()), RECEIPT_WIDTH - MARGIN - 40, y + LINE_HEIGHT, 8);
                }
                
                y = drawText(contentStream, "TOTAL:", MARGIN, y, 10);
                drawText(contentStream, formatCurrency(sale.getTotalAmount(), settings.getCurrency()), RECEIPT_WIDTH - MARGIN - 40, y + LINE_HEIGHT, 10);
                
                y -= LINE_HEIGHT / 2;
                y = drawText(contentStream, "Payment: " + sale.getPaymentMethod(), MARGIN, y, 8);
                
                y -= LINE_HEIGHT;
                y = drawDashedLine(contentStream, y);
                
                // Footer
                if (settings.getReceiptFooter() != null) {
                    y = drawCenteredText(contentStream, settings.getReceiptFooter(), y, 8);
                }
                y = drawCenteredText(contentStream, "Thank you for your purchase!", y, 8);
                if (settings.getTaxId() != null) {
                    y = drawCenteredText(contentStream, "Tax ID: " + settings.getTaxId(), y, 7);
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
        SaleResponse sale = saleService.getSaleById(saleId);
        byte[] pdfReceipt = generateReceiptPdf(saleId);
        
        String subject = "Receipt #" + sale.getReceiptNumber();
        String body = "Dear " + (sale.getCustomerName() != null ? sale.getCustomerName() : "Customer") + ",\n\n" +
                "Thank you for your purchase. Please find your receipt attached.\n\n" +
                "Receipt Number: " + sale.getReceiptNumber() + "\n" +
                "Date: " + sale.getSaleTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) + "\n" +
                "Total: " + sale.getTotalAmount() + "\n\n" +
                "Best regards";
        
        emailService.sendEmailWithAttachment(emailAddress, subject, body, pdfReceipt, "receipt.pdf");
    }
    
    // PDF Helper methods
    private float drawText(PDPageContentStream stream, String text, float x, float y, float fontSize) throws IOException {
        stream.beginText();
        stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), fontSize);
        stream.newLineAtOffset(x, y);
        stream.showText(text != null ? text : "");
        stream.endText();
        return y - LINE_HEIGHT;
    }
    
    private float drawCenteredText(PDPageContentStream stream, String text, float y, float fontSize) throws IOException {
        if (text == null) return y;
        PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        float textWidth = font.getStringWidth(text) / 1000 * fontSize;
        float x = (RECEIPT_WIDTH - textWidth) / 2;
        return drawText(stream, text, x, y, fontSize);
    }
    
    private float drawDashedLine(PDPageContentStream stream, float y) throws IOException {
        stream.setLineDashPattern(new float[]{3}, 0);
        stream.moveTo(MARGIN, y);
        stream.lineTo(RECEIPT_WIDTH - MARGIN, y);
        stream.stroke();
        return y - LINE_HEIGHT;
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
