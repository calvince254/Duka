package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.CartReservationRequest;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.StockLot;
import duka.calpectechnologies.co.ke.entity.StockReservation;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.StockLotRepository;
import duka.calpectechnologies.co.ke.repository.StockReservationRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class StockReservationService {

    private static final int RESERVATION_MINUTES = 30;
    private static final int MAX_CART_REF_LENGTH = 80;

    private final StockReservationRepository reservationRepository;
    private final ProductRepository productRepository;
    private final StockLotRepository stockLotRepository;
    private final UserRepository userRepository;

    private record PriceKey(Long productId, java.math.BigDecimal price) {}

    /**
     * Replaces a cart's reservations with the given items. Availability is
     * checked per selling price against stock minus what other carts hold, and
     * products are row-locked in id order so two sellers cannot reserve the
     * last unit at the same time.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<StockReservation> replaceCart(Long tenantId, Long sellerId, CartReservationRequest request) {
        String cartRef = normalizeCartRef(request.cartRef());
        User seller = requireSeller(tenantId, sellerId);

        List<CartReservationRequest.Item> requestedItems = request.items() == null
                ? List.of()
                : request.items().stream()
                        .filter(item -> item.quantity() != null && item.quantity() > 0)
                        .toList();
        if (requestedItems.isEmpty()) {
            reservationRepository.deleteAll(
                    reservationRepository.findByTenantIdAndCartRef(tenantId, cartRef));
            return List.of();
        }

        List<Long> productIds = requestedItems.stream()
                .map(CartReservationRequest.Item::productId)
                .distinct()
                .sorted()
                .toList();
        Map<Long, Product> productsById = productRepository.findAllForUpdate(productIds, tenantId)
                .stream()
                .collect(java.util.stream.Collectors.toMap(Product::getId, p -> p));
        if (productsById.size() != productIds.size()) {
            Long missing = productIds.stream()
                    .filter(id -> !productsById.containsKey(id))
                    .findFirst().orElse(null);
            throw new ResourceNotFoundException("Product", "id", missing);
        }

        reservationRepository.deleteAll(
                reservationRepository.findByTenantIdAndCartRef(tenantId, cartRef));

        Map<PriceKey, Integer> quantities = new LinkedHashMap<>();
        for (CartReservationRequest.Item item : requestedItems) {
            Product product = productsById.get(item.productId());
            java.math.BigDecimal price = item.unitPrice() != null
                    ? item.unitPrice().setScale(2, java.math.RoundingMode.HALF_UP)
                    : product.getPrice();
            if (price == null || price.signum() <= 0) {
                throw new BadRequestException(product.getName()
                        + " has no selling price. Restock it in Inventory first.");
            }
            quantities.merge(new PriceKey(item.productId(), price), item.quantity(), Integer::sum);
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusMinutes(RESERVATION_MINUTES);
        List<StockReservation> reservations = new ArrayList<>();

        for (Long productId : productIds) {
            Product product = productsById.get(productId);
            int onHand = product.getQuantity() == null ? 0 : product.getQuantity();
            long reservedForProduct = reservationRepository.sumActiveExcludingCart(
                    tenantId, productId, cartRef, now);
            int requestedForProduct = quantities.entrySet().stream()
                    .filter(e -> e.getKey().productId().equals(productId))
                    .mapToInt(Map.Entry::getValue)
                    .sum();
            long availableForProduct = Math.max(0, onHand - reservedForProduct);
            if (requestedForProduct > availableForProduct) {
                throw new BadRequestException(product.getName() + " only has "
                        + availableForProduct + " available. Another seller may have taken the rest.");
            }

            List<StockLot> lots = stockLotRepository
                    .findByTenantIdAndProductIdAndQuantityRemainingGreaterThanOrderByCreatedAtAscIdAsc(
                            tenantId, productId, 0);
            int batchedUnits = lots.stream()
                    .mapToInt(lot -> lot.getQuantityRemaining() == null ? 0 : lot.getQuantityRemaining())
                    .sum();
            int legacyUnits = Math.max(0, onHand - Math.min(batchedUnits, onHand));

            for (Map.Entry<PriceKey, Integer> entry : quantities.entrySet()) {
                PriceKey key = entry.getKey();
                if (!key.productId().equals(productId)) {
                    continue;
                }
                long atPrice = lots.stream()
                        .filter(lot -> lot.getSellingPrice() != null
                                && lot.getSellingPrice().compareTo(key.price()) == 0)
                        .mapToInt(lot -> lot.getQuantityRemaining() == null ? 0 : lot.getQuantityRemaining())
                        .sum();
                if (key.price().compareTo(product.getPrice()) == 0) {
                    atPrice += legacyUnits;
                }
                long reservedAtPrice = reservationRepository.sumActiveExcludingCartAtPrice(
                        tenantId, productId, cartRef, now, key.price(), product.getPrice());
                long availableAtPrice = Math.max(0, atPrice - reservedAtPrice);
                if (entry.getValue() > availableAtPrice) {
                    throw new BadRequestException(product.getName() + " only has "
                            + availableAtPrice + " available at KES "
                            + key.price().stripTrailingZeros().toPlainString()
                            + ". Another seller may have taken the rest.");
                }
                reservations.add(StockReservation.builder()
                        .tenantId(tenantId)
                        .cartRef(cartRef)
                        .sellerId(seller.getId())
                        .sellerName(seller.getName())
                        .productId(productId)
                        .productName(product.getName())
                        .quantity(entry.getValue())
                        .unitPrice(key.price())
                        .createdAt(now)
                        .expiresAt(expiresAt)
                        .build());
            }
        }
        return reservationRepository.saveAll(reservations);
    }

    /** Availability of one product after active reservations. */
    @Transactional(readOnly = true)
    public Map<String, Object> availability(Long tenantId, Long productId) {
        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        int onHand = product.getQuantity() == null ? 0 : product.getQuantity();
        long reserved = reservationRepository.sumActiveForProduct(
                tenantId, productId, LocalDateTime.now());
        int available = (int) Math.max(0, onHand - reserved);
        return Map.of(
                "productId", productId,
                "onHand", onHand,
                "reserved", reserved,
                "available", available);
    }

    @Transactional
    public void releaseCart(Long tenantId, String cartRef) {
        reservationRepository.deleteAll(
                reservationRepository.findByTenantIdAndCartRef(tenantId, normalizeCartRef(cartRef)));
    }

    @Transactional
    public void releaseCartForSale(Long tenantId, String cartRef, Long sellerId) {
        if (cartRef == null || cartRef.isBlank()) {
            return;
        }
        reservationRepository.findByTenantIdAndCartRef(tenantId, normalizeCartRef(cartRef)).stream()
                .filter(reservation -> reservation.getSellerId().equals(sellerId))
                .forEach(reservationRepository::delete);
    }

    /** Expired carts are returned to the shelf even if the seller never came back. */
    @Scheduled(fixedDelay = 120_000)
    @Transactional
    public void purgeExpired() {
        long removed = reservationRepository.deleteByExpiresAtBefore(LocalDateTime.now());
        if (removed > 0) {
            log.debug("Released {} expired stock reservation(s)", removed);
        }
    }

    private User requireSeller(Long tenantId, Long sellerId) {
        User seller = userRepository.findByIdAndTenantId(sellerId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", sellerId));
        if (!Boolean.TRUE.equals(seller.getCanSell())) {
            throw new BadRequestException(
                    "You are not allowed to sell. Ask the owner to enable selling for your account.");
        }
        return seller;
    }

    private String normalizeCartRef(String cartRef) {
        String value = cartRef == null ? "" : cartRef.trim();
        if (value.isEmpty()) {
            throw new BadRequestException("Cart reference is required");
        }
        return value.length() > MAX_CART_REF_LENGTH ? value.substring(0, MAX_CART_REF_LENGTH) : value;
    }
}
