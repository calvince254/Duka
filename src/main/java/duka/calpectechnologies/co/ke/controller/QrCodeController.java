package duka.calpectechnologies.co.ke.controller;

import com.google.zxing.WriterException;
import duka.calpectechnologies.co.ke.dto.PrintSheetRequest;
import duka.calpectechnologies.co.ke.dto.ProductResponse;
import duka.calpectechnologies.co.ke.dto.QrLabelSheetRequest;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.ProductService;
import duka.calpectechnologies.co.ke.service.QrCodeService;
import duka.calpectechnologies.co.ke.service.QrCodeService.ProductLabel;
import duka.calpectechnologies.co.ke.service.QrLabelTokenService;
import duka.calpectechnologies.co.ke.service.TenantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/qrcode")
@RequiredArgsConstructor
public class QrCodeController {

    private final QrCodeService qrCodeService;
    private final ProductService productService;
    private final QrLabelTokenService qrLabelTokenService;
    private final TenantService tenantService;

    /**
     * Download a single product QR code as png, jpg, svg or pdf.
     * For pdf, {@code count} controls how many grid labels the sheet contains.
     * A {@code price} pins the labels to that selling price, so scanning shows it.
     */
    @GetMapping("/generate/{productId}")
    @PreAuthorize("hasPermission(null, 'qrcode:generate')")
    public ResponseEntity<byte[]> generateQrCode(@PathVariable Long productId,
                                                 @RequestParam(defaultValue = "png") String format,
                                                 @RequestParam(defaultValue = "1") int count,
                                                 @RequestParam(required = false) BigDecimal price)
            throws WriterException, IOException {
        Long tenantId = TenantContext.getCurrentTenant();
        ProductResponse product = productService.getProduct(productId, tenantId);

        String qrToken = product.getQrCodeValue();
        int available = product.getQuantity() == null ? 0 : product.getQuantity();
        if (price != null) {
            qrToken = qrLabelTokenService.getOrCreate(tenantId, productId, price).getQrToken();
            available = Math.min(available, qrLabelTokenService.remainingAtPrice(tenantId, productId, price));
        }

        String normalized = format.toLowerCase(Locale.ROOT);
        byte[] content;
        MediaType contentType;
        String extension;

        switch (normalized) {
            case "jpg", "jpeg" -> {
                content = qrCodeService.generateQrJpeg(qrToken);
                contentType = MediaType.IMAGE_JPEG;
                extension = "jpg";
            }
            case "svg" -> {
                content = qrCodeService.generateQrSvg(qrToken)
                        .getBytes(StandardCharsets.UTF_8);
                contentType = MediaType.parseMediaType("image/svg+xml");
                extension = "svg";
            }
            case "pdf" -> {
                if (available < 1) {
                    throw new BadRequestException(
                            "No stock on hand to label for " + product.getName());
                }
                int copies = Math.min(Math.min(Math.max(count, 1), available), 1000);
                BigDecimal labelPrice = price != null ? price : product.getPrice();
                List<ProductLabel> pdfLabels = new ArrayList<>(copies);
                for (int i = 0; i < copies; i++) {
                    pdfLabels.add(toLabel(product, qrToken, labelPrice));
                }
                content = qrCodeService.generatePrintSheet(pdfLabels, true, shopLabel(tenantId));
                contentType = MediaType.APPLICATION_PDF;
                extension = "pdf";
            }
            default -> {
                content = qrCodeService.generateQrCode(qrToken);
                contentType = MediaType.IMAGE_PNG;
                extension = "png";
            }
        }

        return ResponseEntity.ok()
                .contentType(contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"qr-" + qrToken + "." + extension + "\"")
                .body(content);
    }

    /**
     * Generate a printable PDF sheet containing one label per not-yet-labeled unit.
     * Products whose labels are already up to date are skipped; only units added
     * since the last run are printed.
     */
    @PostMapping("/print-sheet")
    @PreAuthorize("hasPermission(null, 'qrcode:print')")
    public ResponseEntity<byte[]> generatePrintSheet(@Valid @RequestBody PrintSheetRequest request) 
            throws WriterException, IOException {
        Long tenantId = TenantContext.getCurrentTenant();
        
        List<ProductLabel> labels = new ArrayList<>();
        Map<Long, Integer> generatedUpTo = new HashMap<>();

        for (Long productId : request.getProductIds()) {
            ProductResponse product = productService.getProduct(productId, tenantId);
            int quantity = product.getQuantity() == null ? 0 : product.getQuantity();
            int labeled = product.getQrLabeledQty() == null ? 0 : product.getQrLabeledQty();
            int pending = Math.max(0, quantity - labeled);
            if (pending == 0) {
                continue;
            }
            for (int i = 0; i < pending; i++) {
                labels.add(toLabel(product));
            }
            generatedUpTo.put(productId, quantity);
        }

        if (labels.isEmpty()) {
            throw new BadRequestException(
                    "No new QR labels to generate. All selected items are already labeled - add stock or reset labels to reprint.");
        }

        byte[] pdfContent = qrCodeService.generatePrintSheet(labels,
                Boolean.TRUE.equals(request.getIncludeLabel()), shopLabel(tenantId));
        generatedUpTo.forEach((productId, quantity) ->
                productService.markQrLabelsGenerated(productId, tenantId, quantity));

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, 
                        "attachment; filename=\"qr-labels.pdf\"")
                .header("X-Label-Count", String.valueOf(labels.size()))
                .body(pdfContent);
    }

    /**
     * Print a PDF sheet for an ad-hoc selection of variants and label counts.
     * This is a cart print job: it does not change the generated-label counters.
     */
    @PostMapping("/label-sheet")
    @PreAuthorize("hasPermission(null, 'qrcode:print')")
    public ResponseEntity<byte[]> generateLabelSheet(@Valid @RequestBody QrLabelSheetRequest request)
            throws WriterException, IOException {
        Long tenantId = TenantContext.getCurrentTenant();

        List<ProductLabel> labels = new ArrayList<>();
        for (QrLabelSheetRequest.Item item : request.getItems()) {
            ProductResponse product = productService.getProduct(item.getProductId(), tenantId);
            int available = product.getQuantity() == null ? 0 : product.getQuantity();
            String qrToken = product.getQrCodeValue();
            if (item.getPrice() != null) {
                qrToken = qrLabelTokenService
                        .getOrCreate(tenantId, item.getProductId(), item.getPrice())
                        .getQrToken();
                available = Math.min(available,
                        qrLabelTokenService.remainingAtPrice(tenantId, item.getProductId(), item.getPrice()));
            }
            if (available < 1) {
                throw new BadRequestException(
                        "No stock on hand to label for " + product.getName());
            }
            int copies = Math.min(Math.min(Math.max(item.getCount(), 1), available), 1000);
            BigDecimal labelPrice = item.getPrice() != null ? item.getPrice() : product.getPrice();
            for (int i = 0; i < copies; i++) {
                labels.add(toLabel(product, qrToken, labelPrice));
            }
        }

        byte[] pdfContent = qrCodeService.generatePrintSheet(labels, true, shopLabel(tenantId));

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"qr-cart.pdf\"")
                .header("X-Label-Count", String.valueOf(labels.size()))
                .body(pdfContent);
    }

    /**
     * Reset the generated-label counter so a product's full stock can be reprinted
     */
    @PostMapping("/reset/{productId}")
    @PreAuthorize("hasPermission(null, 'qrcode:generate')")
    public ResponseEntity<Void> resetQrLabels(@PathVariable Long productId) {
        productService.resetQrLabels(productId, TenantContext.getCurrentTenant());
        return ResponseEntity.noContent().build();
    }

    /**
     * Footer brand on printed labels: the shop's own business name (first word),
     * never the platform name.
     */
    private String shopLabel(Long tenantId) {
        String name = tenantService.getTenantById(tenantId).getName();
        if (name == null || name.isBlank()) {
            return "";
        }
        return name.trim().split("\\s+")[0];
    }

    /**
     * Label title is the family name with the variant detail on its own line,
     * so variants that share a long name prefix stay distinguishable on printouts.
     */
    private ProductLabel toLabel(ProductResponse product) {
        return toLabel(product, product.getQrCodeValue(), product.getPrice());
    }

    private ProductLabel toLabel(ProductResponse product, String qrToken, BigDecimal price) {
        String title = product.getGroupName() != null && !product.getGroupName().isBlank()
                ? product.getGroupName()
                : product.getName();
        String detail = product.getVariantAttributes() != null && !product.getVariantAttributes().isBlank()
                ? product.getVariantAttributes()
                : product.getCategory();
        return new ProductLabel(qrToken, title, detail, formatLabelPrice(price));
    }

    /**
     * Price printed rotated on the label's right edge, e.g. "KSh 260" or "KSh 1,250".
     */
    private String formatLabelPrice(BigDecimal price) {
        if (price == null || price.signum() <= 0) {
            return null;
        }
        BigDecimal stripped = price.stripTrailingZeros();
        String amount = stripped.scale() <= 0
                ? String.format(Locale.US, "%,d", stripped.toBigIntegerExact())
                : String.format(Locale.US, "%,." + stripped.scale() + "f", price);
        return "KSh " + amount;
    }
}
