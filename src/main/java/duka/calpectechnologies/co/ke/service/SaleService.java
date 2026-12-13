package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.*;
import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.Sale;
import duka.calpectechnologies.co.ke.entity.SaleLineItem;
import duka.calpectechnologies.co.ke.entity.SaleLotAllocation;
import duka.calpectechnologies.co.ke.entity.SaleRefund;
import duka.calpectechnologies.co.ke.entity.StockLot;
import duka.calpectechnologies.co.ke.entity.StockMovement;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.DuplicateSaleReferenceException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.SaleLotAllocationRepository;
import duka.calpectechnologies.co.ke.repository.SaleRefundRepository;
import duka.calpectechnologies.co.ke.repository.SaleRepository;
import duka.calpectechnologies.co.ke.repository.StockLotRepository;
import duka.calpectechnologies.co.ke.repository.StockMovementRepository;
import duka.calpectechnologies.co.ke.repository.StockReservationRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionRepository;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SaleService {

    private final SaleRepository saleRepository;
    private final SaleRefundRepository saleRefundRepository;
    private final SaleLotAllocationRepository saleLotAllocationRepository;
    private final ProductRepository productRepository;
    private final StockLotRepository stockLotRepository;
    private final StockMovementRepository stockMovementRepository;
    private final StockReservationRepository stockReservationRepository;
    private final UserRepository userRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final StockReservationService stockReservationService;
    private final CommissionBillingService commissionBillingService;

    // Default tax rate - will come from TenantSettings in Module 9
    private static final BigDecimal DEFAULT_TAX_RATE = new BigDecimal("0.16"); // 16% VAT

    private record PriceKey(Long productId, BigDecimal price) {}

    /**
     * Create a new sale using TenantContext
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SaleResponse createSale(SaleRequest request, Long userId) {
        Long tenantId = TenantContext.getCurrentTenant();
        return createSale(request, userId, tenantId);
    }

    /**
     * Create a new sale (called by sync endpoint, not directly from live call)
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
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
        String reference = normalizeReference(request.getReferenceNumber());
        if (reference != null) {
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

        // Merge duplicate lines per product + selling price, then lock every
        // product involved (ascending id) so simultaneous sales, reservations
        // and restocks are serialized instead of overselling.
        Map<PriceKey, Integer> requestedByPrice = new LinkedHashMap<>();
        for (SaleLineItemRequest item : request.getLineItems()) {
            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new BadRequestException("Every sale line needs a quantity of at least 1");
            }
            BigDecimal price = item.getUnitPrice() == null
                    ? null : item.getUnitPrice().setScale(2, RoundingMode.HALF_UP);
            requestedByPrice.merge(new PriceKey(item.getProductId(), price),
                    item.getQuantity(), Integer::sum);
        }
        Set<Long> productIds = requestedByPrice.keySet().stream()
                .map(PriceKey::productId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<Product> lockedProducts = productRepository.findAllForUpdate(
                productIds.stream().sorted().toList(), tenantId);
        if (lockedProducts.size() != productIds.size()) {
            throw new ResourceNotFoundException("Product", "id",
                    productIds.stream().filter(id -> lockedProducts.stream()
                                    .noneMatch(p -> p.getId().equals(id)))
                            .findFirst().orElse(null));
        }
        Map<Long, Product> productsById = lockedProducts.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        LocalDateTime now = LocalDateTime.now();
        Sale sale = Sale.builder()
                .tenantId(tenantId)
                .userId(userId)
                .paymentMethod(request.getPaymentMethod())
                .notes(request.getNotes())
                .deviceId(request.getDeviceId())
                .referenceNumber(reference)
                .customerName(request.getCustomerName())
                .customerEmail(request.getCustomerEmail())
                .createdAt(resolveSaleTime(request, now))
                .build();
        if (sale.getReferenceNumber() == null) {
            sale.setReferenceNumber(Sale.generateReferenceNumber());
        }

        Map<Long, Integer> previousStock = new HashMap<>();
        Map<Long, Integer> soldUnits = new HashMap<>();
        Map<Long, List<StockLot>> lotsByProduct = new HashMap<>();
        Map<Long, Integer> legacyByProduct = new HashMap<>();
        Map<Long, Integer> requestedPerProduct = new HashMap<>();
        requestedByPrice.forEach((key, quantity) ->
                requestedPerProduct.merge(key.productId(), quantity, Integer::sum));
        BigDecimal grossTotal = BigDecimal.ZERO;

        // Legacy units (rollup stock with no batch behind it) stay fixed for
        // the whole sale; lots consumed at one price must not inflate them.
        for (Long productId : productsById.keySet()) {
            Product product = productsById.get(productId);
            int onHand = product.getQuantity() == null ? 0 : product.getQuantity();
            List<StockLot> lots = stockLotRepository
                    .findByTenantIdAndProductIdAndQuantityRemainingGreaterThanOrderByCreatedAtAscIdAsc(
                            tenantId, productId, 0);
            lotsByProduct.put(productId, lots);
            int batchedUnits = lots.stream()
                    .mapToInt(lot -> lot.getQuantityRemaining() == null ? 0 : lot.getQuantityRemaining())
                    .sum();
            legacyByProduct.put(productId,
                    Math.max(0, onHand - Math.min(batchedUnits, onHand)));
        }

        for (Map.Entry<PriceKey, Integer> entry : requestedByPrice.entrySet()) {
            Long productId = entry.getKey().productId();
            Product product = productsById.get(productId);
            if (!product.isActive()) {
                throw new BadRequestException(product.getName()
                        + " is no longer available for sale. Refresh the product list.");
            }
            BigDecimal requestedPrice = entry.getKey().price() != null
                    ? entry.getKey().price() : product.getPrice();
            if (requestedPrice == null || requestedPrice.signum() <= 0) {
                throw new BadRequestException(product.getName()
                        + " has no selling price. Restock it in Inventory first.");
            }
            int requested = entry.getValue();
            BigDecimal wholesalePrice = wholesaleUnitPriceFor(product,
                    requestedPerProduct.getOrDefault(productId, 0));
            // Stock is still allocated from the tier the buyer chose; only the
            // amount charged drops once the whole product line reaches wholesale.
            BigDecimal chargedPrice = wholesalePrice != null
                    && wholesalePrice.compareTo(requestedPrice) < 0
                    ? wholesalePrice : requestedPrice;

            int onHand = product.getQuantity() == null ? 0 : product.getQuantity();
            previousStock.putIfAbsent(productId, onHand);

            List<StockLot> lots = lotsByProduct.get(productId);
            int legacyUnits = legacyByProduct.getOrDefault(productId, 0);

            long lotUnitsAtPrice = lots.stream()
                    .filter(lot -> lot.getSellingPrice() != null
                            && lot.getSellingPrice().compareTo(requestedPrice) == 0)
                    .mapToInt(lot -> lot.getQuantityRemaining() == null ? 0 : lot.getQuantityRemaining())
                    .sum();
            // Unbatched stock only sells at the product's current catalog price.
            long legacyAtPrice = requestedPrice.compareTo(product.getPrice()) == 0 ? legacyUnits : 0;
            long availableAtPrice = lotUnitsAtPrice + legacyAtPrice;

            if (requested > availableAtPrice) {
                throw new BadRequestException(product.getName() + " only has "
                        + availableAtPrice + " left at KES "
                        + requestedPrice.stripTrailingZeros().toPlainString()
                        + ". Stock priced differently cannot be used for this price.");
            }

            // Stock held for other sellers' carts cannot be sold by this one.
            String cartRef = request.getCartRef() == null ? "" : request.getCartRef().trim();
            int requestedForProduct = requestedByPrice.entrySet().stream()
                    .filter(e -> e.getKey().productId().equals(productId))
                    .mapToInt(Map.Entry::getValue)
                    .sum();
            long reservedForProduct = stockReservationRepository.sumActiveExcludingCart(
                    tenantId, productId, cartRef, now);
            long availableForProduct = Math.max(0, onHand - reservedForProduct);
            if (requestedForProduct > availableForProduct) {
                throw new BadRequestException(product.getName() + " only has "
                        + availableForProduct + " available right now. Another seller may have taken the rest.");
            }
            long reservedAtPrice = stockReservationRepository.sumActiveExcludingCartAtPrice(
                    tenantId, productId, cartRef, now, requestedPrice, product.getPrice());
            long sellableAtPrice = Math.max(0, availableAtPrice - reservedAtPrice);
            if (requested > sellableAtPrice) {
                throw new BadRequestException(product.getName() + " only has "
                        + sellableAtPrice + " available at KES "
                        + requestedPrice.stripTrailingZeros().toPlainString()
                        + " right now. Another seller may have taken the rest.");
            }

            int remaining = requested;
            if (legacyAtPrice > 0) {
                int legacyTake = Math.min(remaining, legacyUnits);
                if (legacyTake > 0) {
                    addLine(sale, product, legacyTake, chargedPrice, product.getCostPrice());
                    addAllocation(sale, product, null, legacyTake, requestedPrice);
                    grossTotal = grossTotal.add(lineTotal(chargedPrice, legacyTake));
                    remaining -= legacyTake;
                }
            }
            for (StockLot lot : lots) {
                if (remaining <= 0) {
                    break;
                }
                if (lot.getSellingPrice() == null
                        || lot.getSellingPrice().compareTo(requestedPrice) != 0) {
                    continue;
                }
                int take = Math.min(remaining, lot.getQuantityRemaining());
                if (take <= 0) {
                    continue;
                }
                BigDecimal lotCost = lot.getUnitCost() != null
                        ? lot.getUnitCost() : product.getCostPrice();
                addLine(sale, product, take, chargedPrice, lotCost);
                addAllocation(sale, product, lot.getId(), take, requestedPrice);
                grossTotal = grossTotal.add(lineTotal(chargedPrice, take));
                lot.setQuantityRemaining(lot.getQuantityRemaining() - take);
                stockLotRepository.save(lot);
                remaining -= take;
            }
            if (remaining > 0) {
                throw new BadRequestException(product.getName() + " only has "
                        + availableAtPrice + " left at KES "
                        + requestedPrice.stripTrailingZeros().toPlainString()
                        + ". Stock priced differently cannot be used for this price.");
            }
            soldUnits.merge(productId, requested, Integer::sum);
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

        Sale savedSale;
        try {
            savedSale = saleRepository.saveAndFlush(sale);
        } catch (DataIntegrityViolationException e) {
            // A simultaneous upload used the same reference first.
            throw new DuplicateSaleReferenceException(sale.getReferenceNumber());
        }

        // Stock and its history are written from the locked rows, so the
        // previous/new figures reflect this sale exactly.
        String userName = user.getName();
        for (Map.Entry<Long, Integer> entry : soldUnits.entrySet()) {
            Product product = productsById.get(entry.getKey());
            int previous = previousStock.get(entry.getKey());
            int newStock = previous - entry.getValue();
            product.setQuantity(newStock);
            productRepository.save(product);
            stockMovementRepository.save(StockMovement.builder()
                    .tenantId(tenantId)
                    .productId(product.getId())
                    .quantity(-entry.getValue())
                    .previousStock(previous)
                    .newStock(newStock)
                    .source("SALE")
                    .note("Sale " + savedSale.getReferenceNumber())
                    .createdBy(userName)
                    .build());
        }

        stockReservationService.releaseCartForSale(tenantId, request.getCartRef(), userId);
        log.info("Sale created: {} with {} items, total: {} (discount: {}) for tenant {}",
                savedSale.getReferenceNumber(), savedSale.getLineItems().size(), payable, discount, tenantId);

        return toResponse(savedSale, user.getName());
    }

    private String normalizeReference(String reference) {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        String value = reference.trim();
        if (value.length() > 50) {
            throw new BadRequestException("Sale reference must be 50 characters or fewer");
        }
        return value;
    }

    /** Offline sales keep the moment they happened; future timestamps are clamped to now. */
    private LocalDateTime resolveSaleTime(SaleRequest request, LocalDateTime now) {
        LocalDateTime saleTime = request.getSaleTime();
        if (saleTime == null && request.getClientTimestamp() != null) {
            saleTime = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(request.getClientTimestamp()), ZoneId.systemDefault());
        }
        if (saleTime == null) {
            return now;
        }
        return saleTime.isAfter(now) ? now : saleTime;
    }

    private void addLine(Sale sale, Product product, int quantity,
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
        sale.getLineItems().add(line);
    }

    private void addAllocation(Sale sale, Product product, Long stockLotId,
                               int quantity, BigDecimal unitPrice) {
        sale.getLotAllocations().add(SaleLotAllocation.builder()
                .tenantId(sale.getTenantId())
                .sale(sale)
                .productId(product.getId())
                .stockLotId(stockLotId)
                .quantity(quantity)
                .unitPrice(unitPrice)
                .build());
    }

    private BigDecimal lineTotal(BigDecimal unitPrice, int quantity) {
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Wholesale unit price for a product once the sale's total quantity for it
     * reaches the configured minimum; null when wholesale does not apply.
     */
    private BigDecimal wholesaleUnitPriceFor(Product product, int requestedQuantity) {
        if (!product.isWholesaleEnabled()
                || product.getWholesaleMinQty() == null
                || product.getWholesalePrice() == null
                || requestedQuantity < product.getWholesaleMinQty()) {
            return null;
        }
        return product.getWholesalePrice();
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
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RefundResponse processRefund(RefundRequest request, Long processedBy, Long tenantId) {
        Sale originalSale = saleRepository.findByIdAndTenantId(request.getSaleId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Sale", "id", request.getSaleId()));

        if (originalSale.getStatus() == Sale.SaleStatus.REFUNDED) {
            throw new BadRequestException("This sale has already been refunded");
        }
        if (originalSale.getStatus() == Sale.SaleStatus.VOIDED) {
            throw new BadRequestException("Cannot refund a voided sale");
        }

        BigDecimal saleTotal = originalSale.getTotal() == null
                ? BigDecimal.ZERO : originalSale.getTotal().setScale(2, RoundingMode.HALF_UP);
        BigDecimal refundAmount = request.getRefundAmount() == null
                ? saleTotal : request.getRefundAmount().setScale(2, RoundingMode.HALF_UP);
        if (refundAmount.signum() <= 0) {
            throw new BadRequestException("Refund amount must be greater than 0");
        }
        if (refundAmount.compareTo(saleTotal) != 0) {
            throw new BadRequestException(
                    "Only full refunds are supported: the whole sale of KES " + saleTotal + " is returned.");
        }

        // Lock the products involved, in id order, before touching stock.
        Set<Long> productIds = originalSale.getLineItems().stream()
                .map(SaleLineItem::getProductId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, Product> productsById = productRepository
                .findAllForUpdate(productIds.stream().sorted().toList(), tenantId)
                .stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        // Put units back into the exact batches they were sold from.
        List<SaleLotAllocation> allocations =
                saleLotAllocationRepository.findByTenantIdAndSaleId(tenantId, originalSale.getId());
        for (SaleLotAllocation allocation : allocations) {
            if (allocation.getStockLotId() == null) {
                continue;
            }
            stockLotRepository.findById(allocation.getStockLotId())
                    .filter(lot -> lot.getTenantId().equals(tenantId))
                    .ifPresent(lot -> {
                        int cap = lot.getQuantityReceived() == null
                                ? lot.getQuantityRemaining() + allocation.getQuantity()
                                : lot.getQuantityReceived();
                        lot.setQuantityRemaining(Math.min(cap,
                                lot.getQuantityRemaining() + allocation.getQuantity()));
                        stockLotRepository.save(lot);
                    });
        }

        SaleRefund refund = SaleRefund.builder()
                .tenantId(tenantId)
                .originalSaleId(originalSale.getId())
                .refundAmount(refundAmount)
                .processedBy(processedBy)
                .reason(request.getReason())
                .build();
        SaleRefund savedRefund = saleRefundRepository.save(refund);

        originalSale.setStatus(Sale.SaleStatus.REFUNDED);
        saleRepository.save(originalSale);

        // Restore the rollup quantity and record the movement.
        String userName = userRepository.findByIdAndTenantId(processedBy, tenantId)
                .map(User::getName)
                .orElse(null);
        Map<Long, Integer> unitsByProduct = new LinkedHashMap<>();
        for (SaleLineItem item : originalSale.getLineItems()) {
            unitsByProduct.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }
        for (Map.Entry<Long, Integer> entry : unitsByProduct.entrySet()) {
            Product product = productsById.get(entry.getKey());
            if (product == null) {
                continue;
            }
            int previous = product.getQuantity() == null ? 0 : product.getQuantity();
            int newStock = previous + entry.getValue();
            product.setQuantity(newStock);
            productRepository.save(product);
            stockMovementRepository.save(StockMovement.builder()
                    .tenantId(tenantId)
                    .productId(product.getId())
                    .quantity(entry.getValue())
                    .previousStock(previous)
                    .newStock(newStock)
                    .source("REFUND")
                    .note("Refund " + savedRefund.getReferenceNumber()
                            + " for sale " + originalSale.getReferenceNumber())
                    .createdBy(userName)
                    .build());
        }

        // Give back the commission this sale contributed to a PAYG bill.
        commissionBillingService.applyRefundCredit(tenantId, originalSale, refundAmount);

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
