package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.service.ReceiptService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {
    
    private final ReceiptService receiptService;
    
    public ReceiptController(ReceiptService receiptService) {
        this.receiptService = receiptService;
    }
    
    /**
     * Generate and download a PDF receipt for a sale
     */
    @GetMapping("/{saleId}/pdf")
    @PreAuthorize("hasPermission(null, 'sales:view')")
    public ResponseEntity<byte[]> getReceiptPdf(@PathVariable Long saleId) {
        byte[] pdfContent = receiptService.generateReceiptPdf(saleId);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "receipt-" + saleId + ".pdf");
        
        return ResponseEntity.ok()
                .headers(headers)
                .body(pdfContent);
    }
    
    /**
     * Generate plain text receipt for thermal printers
     */
    @GetMapping("/{saleId}/thermal")
    @PreAuthorize("hasPermission(null, 'sales:view')")
    public ResponseEntity<String> getThermalReceipt(@PathVariable Long saleId) {
        String receipt = receiptService.generateThermalReceipt(saleId);
        
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .body(receipt);
    }
    
    /**
     * Email receipt to customer
     */
    @PostMapping("/{saleId}/email")
    @PreAuthorize("hasPermission(null, 'sales:view')")
    public ResponseEntity<Void> emailReceipt(
            @PathVariable Long saleId,
            @RequestParam String email) {
        receiptService.emailReceipt(saleId, email);
        return ResponseEntity.ok().build();
    }
}
