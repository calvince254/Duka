package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.StoreInquiryCreateRequest;
import duka.calpectechnologies.co.ke.dto.StoreInquiryCreatedResponse;
import duka.calpectechnologies.co.ke.dto.StoreInquiryItemResponse;
import duka.calpectechnologies.co.ke.dto.StoreInquiryResponse;
import duka.calpectechnologies.co.ke.dto.StoreInquirySummaryResponse;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.StoreInquiry;
import duka.calpectechnologies.co.ke.entity.StoreInquiryItem;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.StoreInquiryRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Storefront inquiries: customers send a cart as a message; the shop reads it
 * in the Messaging module. Unread state lives on the server so every device
 * (web, mobile, app) sees the same red count.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StoreInquiryService {

    private static final int MAX_LINES = 50;

    private final StoreInquiryRepository inquiryRepository;
    private final ProductRepository productRepository;

    @Transactional
    public StoreInquiryCreatedResponse create(Long tenantId, StoreInquiryCreateRequest request) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (StoreInquiryCreateRequest.Item item : request.getItems()) {
            quantities.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }
        if (quantities.size() > MAX_LINES) {
            throw new BadRequestException("Too many items in one inquiry. Please send fewer items.");
        }

        List<StoreInquiryItem> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int itemCount = 0;
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            Product product = productRepository.findByIdAndTenantId(entry.getKey(), tenantId)
                    .filter(Product::isActive)
                    .filter(candidate -> Boolean.TRUE.equals(candidate.getOnline()))
                    .orElseThrow(() -> new BadRequestException(
                            "One or more items are no longer available online. Please review your cart."));
            int quantity = entry.getValue();
            BigDecimal unitPrice = product.getPrice() == null ? BigDecimal.ZERO : product.getPrice();
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            total = total.add(lineTotal);
            itemCount += quantity;

            boolean grouped = product.getGroupName() != null && !product.getGroupName().isBlank();
            lines.add(StoreInquiryItem.builder()
                    .productId(product.getId())
                    .productName(grouped ? product.getGroupName().trim() : product.getName())
                    .variantLabel(grouped && product.getVariantAttributes() != null
                            && !product.getVariantAttributes().isBlank()
                            ? product.getVariantAttributes().trim() : null)
                    .unitPrice(unitPrice)
                    .quantity(quantity)
                    .lineTotal(lineTotal)
                    .build());
        }

        StoreInquiry inquiry = StoreInquiry.builder()
                .tenantId(tenantId)
                .referenceNumber("INQ" + System.currentTimeMillis())
                .customerName(request.getCustomerName().trim())
                .customerEmail(request.getCustomerEmail().trim().toLowerCase())
                .customerPhone(request.getCustomerPhone().trim())
                .instructions(trimToNull(request.getInstructions()))
                .status(StoreInquiry.Status.NEW)
                .itemCount(itemCount)
                .estimatedTotal(total)
                .build();
        lines.forEach(inquiry::addItem);

        StoreInquiry saved = inquiryRepository.save(inquiry);
        log.info("Store inquiry {} received for tenant {} ({} item(s))",
                saved.getReferenceNumber(), tenantId, itemCount);
        return StoreInquiryCreatedResponse.builder()
                .referenceNumber(saved.getReferenceNumber())
                .itemCount(saved.getItemCount())
                .estimatedTotal(saved.getEstimatedTotal())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<StoreInquirySummaryResponse> searchInquiries(String status, String search, Pageable pageable) {
        Long tenantId = TenantContext.getCurrentTenant();
        String needle = trimToNull(search);
        return inquiryRepository.searchInquiries(tenantId, parseStatus(status), needle, pageable)
                .map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public StoreInquiryResponse getInquiry(Long id) {
        StoreInquiry inquiry = findInquiry(id);
        return StoreInquiryResponse.builder()
                .id(inquiry.getId())
                .referenceNumber(inquiry.getReferenceNumber())
                .customerName(inquiry.getCustomerName())
                .customerEmail(inquiry.getCustomerEmail())
                .customerPhone(inquiry.getCustomerPhone())
                .instructions(inquiry.getInstructions())
                .status(inquiry.getStatus().name())
                .itemCount(inquiry.getItemCount())
                .estimatedTotal(inquiry.getEstimatedTotal())
                .createdAt(inquiry.getCreatedAt())
                .readAt(inquiry.getReadAt())
                .items(inquiry.getItems().stream()
                        .map(line -> StoreInquiryItemResponse.builder()
                                .productId(line.getProductId())
                                .productName(line.getProductName())
                                .variantLabel(line.getVariantLabel())
                                .unitPrice(line.getUnitPrice())
                                .quantity(line.getQuantity())
                                .lineTotal(line.getLineTotal())
                                .build())
                        .toList())
                .build();
    }

    @Transactional
    public StoreInquiryResponse markRead(Long id) {
        StoreInquiry inquiry = findInquiry(id);
        if (inquiry.getStatus() != StoreInquiry.Status.READ) {
            inquiry.setStatus(StoreInquiry.Status.READ);
            inquiry.setReadAt(LocalDateTime.now());
            inquiryRepository.save(inquiry);
        }
        return getInquiry(id);
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return inquiryRepository.countByTenantIdAndStatus(
                TenantContext.getCurrentTenant(), StoreInquiry.Status.NEW);
    }

    private StoreInquiry findInquiry(Long id) {
        return inquiryRepository.findByIdAndTenantId(id, TenantContext.getCurrentTenant())
                .orElseThrow(() -> new ResourceNotFoundException("Inquiry not found: " + id));
    }

    private StoreInquiry.Status parseStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        try {
            return StoreInquiry.Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unknown inquiry status: " + status);
        }
    }

    private StoreInquirySummaryResponse toSummary(StoreInquiry inquiry) {
        return StoreInquirySummaryResponse.builder()
                .id(inquiry.getId())
                .referenceNumber(inquiry.getReferenceNumber())
                .customerName(inquiry.getCustomerName())
                .customerEmail(inquiry.getCustomerEmail())
                .customerPhone(inquiry.getCustomerPhone())
                .status(inquiry.getStatus().name())
                .itemCount(inquiry.getItemCount())
                .estimatedTotal(inquiry.getEstimatedTotal())
                .hasInstructions(inquiry.getInstructions() != null && !inquiry.getInstructions().isBlank())
                .createdAt(inquiry.getCreatedAt())
                .readAt(inquiry.getReadAt())
                .build();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
