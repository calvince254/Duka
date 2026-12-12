package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.*;
import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.Sale;
import duka.calpectechnologies.co.ke.entity.SaleLineItem;
import duka.calpectechnologies.co.ke.entity.SaleRefund;
import duka.calpectechnologies.co.ke.entity.StockLot;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.SaleRefundRepository;
import duka.calpectechnologies.co.ke.repository.SaleRepository;
import duka.calpectechnologies.co.ke.repository.StockLotRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionRepository;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SaleService {

    private final SaleRepository saleRepository;
    private final SaleRefundRepository saleRefundRepository;
    private final ProductRepository productRepository;
    private final StockLotRepository stockLotRepository;
    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final StockReservationService stockReservationService;

    // Default tax rate - will come from TenantSettings in Module 9
    private static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("0.16"); // 16% VAT

    /**
     * Create a new sale using TenantContext
     */
    @Transactional
    public SaleResponse createSale(SaleRequest request, Long userId) {
        Long tenantId = TenantContext.getCurrentTenant();
        return createSale(request, userId, tenantId);
    }

    /**
     * Create a new sale (called by sync endpoint, not directly from live call)
     */
    @Transactional
    public SaleResponse createSale(SaleRequest request, Long userId, Long tenantId) {
        // Validate and get user
        User user = userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        if (!Boolean.TRUE.equals(user.getCanSell())) {
            throw new BadRequestException(
                    "You are not allowed to sell. Ask the owner to enable selling for your account.");
        }

        // Offline clients retry uploads with the same reference; return the
        // already-recorded sale instead of selling it twice.
        String reference = request.getReferenceNumber();
        if (reference != null && !reference.isBlank()) {
            var existing = saleRepository.findByReferenceNumberAndTenantId(reference, tenantId);
            if (existing.isPresent()) {
                return toResponse(existing.get(), user.getName());
            }
        }

        boolean hasShopLocation = tenantSettingsRepository.findByTenantId(tenantId)
                .map(TenantSettings::getBusinessAddress)
                .map(address -> !address.isBlank())
                .orElse(false);
        if (!hasShopLocation) {
            throw new BadRequestException(
                    "Add your shop location in Settings before you start selling.");
        }

        ensureStockCovers(tenantId, request.getLineItems());

        // Build sale
        Sale sale = Sale.builder()
                .tenantId(tenantId)
                .userId(userId)
                .paymentMethod(request.getPaymentMethod())
                .notes(request.getNotes())
                .deviceId(request.getDeviceId())
                .referenceNumber(request.getReferenceNumber())
                .customerName(request.getCustomerName())
                .customerEmail(request.getCustomerEmail())
                .build();

        BigDecimal grossTotal = BigDecimal.ZERO;

        // Process line items
        for (SaleLineItemRequest itemRequest : request.getLineItems()) {
            Product product = productRepository.findByIdAndTenantId(itemRequest.getProductId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product", "id", itemRequest.getProductId()));

            BigDecimal requestedPrice = itemRequest.getUnitPrice();
            BigDecimal fallbackPrice = requestedPrice != null
                    ? requestedPrice
                    : product.getPrice();
            int requested = itemRequest.getQuantity();
            int remaining = requested;

            // A line sold at a price that exists as a stock batch is bound to
            // that batch: it can never draw from stock bought in at another price.
            boolean priceBound = requestedPrice != null
                    && stockLotRepository.countAtPrice(tenantId, product.getId(), requestedPrice) > 0;
            long availableAtPrice = 0;
            if (priceBound) {
                availableAtPrice = stockLotRepository.sumRemainingAtPrice(
                        tenantId, product.getId(), requestedPrice);
                if (requested > availableAtPrice) {
                    throw new BadRequestException(product.getName() + " only has "
                            + availableAtPrice + " left at KES "
                            + requestedPrice.stripTrailingZeros().toPlainString()
                            + ". Stock priced differently cannot be used for this price.");
                }
            }

            // Stock that predates batches is sold first at the product's current price.
            if (!priceBound) {
                long openLotUnits = stockLotRepository.sumRemaining(tenantId, product.getId());
                int onHand = product.getQuantity() == null ? 0 : product.getQuantity();
                int legacyUnits = (int) Math.max(0, onHand - Math.min(openLotUnits, onHand));
                int legacyTake = Math.min(remaining, legacyUnits);
                if (legacyTake > 0) {
                    SaleLineItem line = buildLineItem(sale, product, legacyTake, fallbackPrice, product.getCostPrice());
                    sale.getLineItems().add(line);
                    grossTotal = grossTotal.add(line.getLineTotal());
                    remaining -= legacyTake;
                }
            }

            // Then consume batches oldest-first, each at the price it was stocked at.
            if (remaining > 0) {
                List<StockLot> lots = stockLotRepository
                        .findByTenantIdAndProductIdAndQuantityRemainingGreaterThanOrderByCreatedAtAscIdAsc(
                                tenantId, product.getId(), 0);
                for (StockLot lot : lots) {
                    if (remaining <= 0) {
                        break;
                    }
                    if (priceBound && (lot.getSellingPrice() == null
                            || lot.getSellingPrice().compareTo(requestedPrice) != 0)) {
                        continue;
                    }
                    int take = Math.min(remaining, lot.getQuantityRemaining());
                    if (take <= 0) {
                        continue;
                    }
                    BigDecimal lotPrice = priceBound
                            ? requestedPrice
                            : (lot.getSellingPrice() != null ? lot.getSellingPrice() : fallbackPrice);
                    BigDecimal lotCost = lot.getUnitCost() != null
                            ? lot.getUnitCost() : product.getCostPrice();
                    SaleLineItem line = buildLineItem(sale, product, take, lotPrice, lotCost);
                    sale.getLineItems().add(line);
                    grossTotal = grossTotal.add(line.getLineTotal());
                    lot.setQuantityRemaining(lot.getQuantityRemaining() - take);
                    stockLotRepository.save(lot);
                    remaining -= take;
                }
                if (priceBound && remaining > 0) {
                    throw new BadRequestException(product.getName() + " only has "
                            + availableAtPrice + " left at KES "
                            + requestedPrice.stripTrailingZeros().toPlainString()
                            + ". Stock priced differently cannot be used for this price.");
                }
            }

            // Batches don't cover the sale (legacy drift): charge the fallback price.
            if (!priceBound && remaining > 0) {
                SaleLineItem line = buildLineItem(sale, product, remaining, fallbackPrice, product.getCostPrice());
                sale.getLineItems().add(line);
                grossTotal = grossTotal.add(line.getLineTotal());
            }

            // Decrement stock
            int stockDelta = -requested;
            productRepository.updateStockDelta(product.getId(), tenantId, stockDelta);
        }

        // Prices already include VAT: total is the sum of line prices and the
        // tax portion is extracted from it rather than added on top. A
        // discount reduces the gross the customer pays, so tax follows it.
        BigDecimal discount = request.getDiscount() != null ? request.getDiscount() : BigDecimal.ZERO;
        if (discount.signum() < 0) {
            discount = BigDecimal.ZERO;
        }
        if (discount.compareTo(grossTotal) > 0) {
            discount = grossTotal;
        }
        BigDecimal payable = grossTotal.subtract(discount);
        BigDecimal taxAmount = payable
                .multiply(DEFAULT_TAX_RATE)
                .divide(BigDecimal.ONE.add(DEFAULT_TAX_RATE), 2, RoundingMode.HALF_UP);
        BigDecimal netSubtotal = payable.subtract(taxAmount);

        sale.setDiscount(discount);
        sale.setSubtotal(netSubtotal);
        sale.setTaxAmount(taxAmount);
        sale.setTotal(payable);
        sale.setStatus(Sale.SaleStatus.COMPLETED);
        sale.setPlatformCommission(calculatePlatformCommission(tenantId, payable));

        Sale savedSale = saleRepository.save(sale);
        stockReservationService.releaseCartForSale(tenantId, request.getCartRef(), userId);
        log.info("Sale created: {} with {} items, total: {} (discount: {}) for tenant {}",
                savedSale.getReferenceNumber(), savedSale.getLineItems().size(), payable, discount, tenantId);

        return toResponse(savedSale, user.getName());
    }

    /**
     * Sums quantities per product so duplicate lines cannot oversell the shelf.
     */
    private void ensureStockCovers(Long tenantId, List<SaleLineItemRequest> lineItems) {
        Map<Long, Integer> requestedByProduct = new HashMap<>();
        for (SaleLineItemRequest item : lineItems) {
            requestedByProduct.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }
        for (Map.Entry<Long, Integer> entry : requestedByProduct.entrySet()) {
            Product product = productRepository.findByIdAndTenantId(entry.getKey(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product", "id", entry.getKey()));
            int onHand = product.getQuantity() == null ? 0 : product.getQuantity();
            if (entry.getValue() > onHand) {
                throw new BadRequestException(product.getName() + " has only " + Math.max(0, onHand)
                        + " in stock. Refresh the cart and try again.");
            }
        }
    }

    /**
     * Pay-as-you-use tenants are charged a percentage of the selling price.
     * Non-commission licenses (fixed, trial) record zero.
     */
    private BigDecimal calculatePlatformCommission(Long tenantId, BigDecimal payable) {
        return subscriptionRepository.findByTenantId(tenantId)
                .filter(subscription -> subscription.getBillingType() == BillingType.COMMISSION)
                .filter(subscription -> subscription.getStatus() == Subscription.SubscriptionStatus.ACTIVE)
                .map(Subscription::getCommissionPercent)
                .filter(percent -> percent != null && percent.signum() > 0)
                .map(percent -> payable.multiply(percent)
                        .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP))
                .orElse(BigDecimal.ZERO);
    }

    private SaleLineItem buildLineItem(Sale sale, Product product, int quantity,
                                       BigDecimal unitPrice, BigDecimal unitCost) {
        SaleLineItem line = SaleLineItem.builder()
                .sale(sale)
                .productId(product.getId())
                .productName(product.getName())
                .productQrCode(product.getQrCodeValue())
                .quantity(quantity)
                .unitPrice(unitPrice)
                .unitCost(unitCost)
                .build();
        line.calculateTotal();
        return line;
    }

    /**
     * Get sale by ID using TenantContext
     */
    @Transactional(readOnly = true)
    public SaleResponse getSaleById(Long saleId) {
        Long tenantId = TenantContext.getCurrentTenant();
        return getSale(saleId, tenantId);
    }

    /**
     * Paginated sales with optional status and free-text filters (receipt,
     * customer, payment method). Newest first via the pageable sort.
     */
    @Transactional(readOnly = true)
    public Page<SaleResponse> searchSales(Long tenantId, Sale.SaleStatus status, String search, Pageable pageable) {
        String needle = search == null ? null : search.trim();
        if (needle != null && needle.isEmpty()) {
            needle = null;
        }
        return saleRepository.searchSales(tenantId, status, needle, pageable)
                .map(sale -> {
                    String userName = getUserName(sale.getUserId(), tenantId);
                    return toResponse(sale, userName);
                });
    }

    /**
     * Get sale by ID
     */
    @Transactional(readOnly = true)
    public SaleResponse getSale(Long saleId, Long tenantId) {
        Sale sale = saleRepository.findByIdAndTenantId(saleId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale", "id", saleId));
        String userName = getUserName(sale.getUserId(), tenantId);
        return toResponse(sale, userName);
    }

    /**
     * Get today's sales summary
     */
    @Transactional(readOnly = true)
    public SalesSummary getTodaySummary(Long tenantId) {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = LocalDate.now().atTime(LocalTime.MAX);

        BigDecimal totalSales = saleRepository.sumTotalByTenantIdAndDateRange(tenantId, startOfDay, endOfDay);
        Long transactionCount = saleRepository.countByTenantIdAndDateRange(tenantId, startOfDay, endOfDay);

        return SalesSummary.builder()
                .totalSales(totalSales != null ? totalSales : BigDecimal.ZERO)
                .transactionCount(transactionCount != null ? transactionCount : 0L)
                .period("today")
                .build();
    }

    /**
     * Process a refund
     */
    @Transactional
    public RefundResponse processRefund(RefundRequest request, Long processedBy, Long tenantId) {
        Sale originalSale = saleRepository.findByIdAndTenantId(request.getSaleId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale", "id", request.getSaleId()));

        if (originalSale.getStatus() == Sale.SaleStatus.REFUNDED) {
            throw new BadRequestException("This sale has already been refunded");
        }

        if (originalSale.getStatus() == Sale.SaleStatus.VOIDED) {
            throw new BadRequestException("Cannot refund a voided sale");
        }

        // Create refund record
        SaleRefund refund = SaleRefund.builder()
                .tenantId(tenantId)
                .originalSaleId(originalSale.getId())
                .refundAmount(request.getRefundAmount() != null ? request.getRefundAmount() : originalSale.getTotal())
                .processedBy(processedBy)
                .reason(request.getReason())
                .build();

        SaleRefund savedRefund = saleRefundRepository.save(refund);

        // Update original sale status
        originalSale.setStatus(Sale.SaleStatus.REFUNDED);
        saleRepository.save(originalSale);

        // Restore stock for each line item
        for (SaleLineItem item : originalSale.getLineItems()) {
            productRepository.updateStockDelta(item.getProductId(), tenantId, item.getQuantity());
        }

        log.info("Refund processed: {} for sale {} by user {}", 
                savedRefund.getReferenceNumber(), originalSale.getReferenceNumber(), processedBy);

        return RefundResponse.builder()
                .refundId(savedRefund.getId())
                .referenceNumber(savedRefund.getReferenceNumber())
                .refundAmount(savedRefund.getRefundAmount())
                .originalSaleRef(originalSale.getReferenceNumber())
                .message("Refund processed successfully")
                .build();
    }

    private String getUserName(Long userId, Long tenantId) {
        return userRepository.findByIdAndTenantId(userId, tenantId)
                .map(User::getName)
                .orElse("Unknown");
    }

    private SaleResponse toResponse(Sale sale, String userName) {
        List<SaleLineItemResponse> lineItems = sale.getLineItems().stream()
                .map(this::toLineItemResponse)
                .collect(Collectors.toList());

        return SaleResponse.builder()
                .id(sale.getId())
                .referenceNumber(sale.getReferenceNumber())
                .receiptNumber(sale.getReferenceNumber())
                .userId(sale.getUserId())
                .userName(userName)
                .customerName(sale.getCustomerName())
                .customerEmail(sale.getCustomerEmail())
                .subtotal(sale.getSubtotal())
                .taxAmount(sale.getTaxAmount())
                .discount(sale.getDiscount() != null ? sale.getDiscount() : BigDecimal.ZERO)
                .totalAmount(sale.getTotal())
                .paymentMethod(sale.getPaymentMethod())
                .status(sale.getStatus().name())
                .notes(sale.getNotes())
                .lineItems(lineItems)
                .saleTime(sale.getCreatedAt())
                .createdAt(sale.getCreatedAt())
                .build();
    }

    private SaleLineItemResponse toLineItemResponse(SaleLineItem item) {
        return SaleLineItemResponse.builder()
                .id(item.getId())
                .productId(item.getProductId())
                .productName(item.getProductName())
                .productQrCode(item.getProductQrCode())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .lineTotal(item.getLineTotal())
                .build();
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class SalesSummary {
        private BigDecimal totalSales;
        private Long transactionCount;
        private String period;
    }
}
