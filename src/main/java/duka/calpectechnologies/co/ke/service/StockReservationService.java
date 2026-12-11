package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.CartReservationRequest;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.StockReservation;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.StockReservationRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final UserRepository userRepository;

    /**
     * Replaces a cart's reservations with the given items. Availability is
     * checked against stock minus what other carts are holding right now.
     */
    @Transactional
    public List<StockReservation> replaceCart(Long tenantId, Long sellerId, CartReservationRequest request) {
        String cartRef = normalizeCartRef(request.cartRef());
        User seller = requireSeller(tenantId, sellerId);
        reservationRepository.deleteAll(reservationRepository.findByTenantIdAndCartRef(tenantId, cartRef));

        Map<Long, Integer> quantities = new LinkedHashMap<>();
        if (request.items() != null) {
            for (CartReservationRequest.Item item : request.items()) {
                if (item.quantity() == null || item.quantity() <= 0) {
                    continue;
                }
                quantities.merge(item.productId(), item.quantity(), Integer::sum);
            }
        }
        if (quantities.isEmpty()) {
            return List.of();
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusMinutes(RESERVATION_MINUTES);
        List<StockReservation> reservations = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            Product product = productRepository.findByIdAndTenantId(entry.getKey(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product", "id", entry.getKey()));
            long reservedByOthers = reservationRepository.sumActiveExcludingCart(
                    tenantId, product.getId(), cartRef, now);
            int onHand = product.getQuantity() == null ? 0 : product.getQuantity();
            long available = Math.max(0, onHand - reservedByOthers);
            if (entry.getValue() > available) {
                throw new BadRequestException(product.getName() + " only has "
                        + available + " available. Another seller may have taken the rest.");
            }
            reservations.add(StockReservation.builder()
                    .tenantId(tenantId)
                    .cartRef(cartRef)
                    .sellerId(seller.getId())
                    .sellerName(seller.getName())
                    .productId(product.getId())
                    .productName(product.getName())
                    .quantity(entry.getValue())
                    .createdAt(now)
                    .expiresAt(expiresAt)
                    .build());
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
