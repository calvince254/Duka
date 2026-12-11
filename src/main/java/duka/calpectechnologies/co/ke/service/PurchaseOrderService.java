package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.*;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.PurchaseOrder;
import duka.calpectechnologies.co.ke.entity.PurchaseOrderLineItem;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.PurchaseOrderRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class PurchaseOrderService {
    
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;
    
    public PurchaseOrderService(PurchaseOrderRepository purchaseOrderRepository,
                                 ProductRepository productRepository,
                                 ProductService productService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.productRepository = productRepository;
        this.productService = productService;
    }
    
    public Page<PurchaseOrderResponse> getAllOrders(Pageable pageable) {
        Long tenantId = TenantContext.getCurrentTenant();
        return purchaseOrderRepository.findByTenantId(tenantId, pageable)
                .map(this::toResponse);
    }
    
    public Page<PurchaseOrderResponse> searchOrders(PurchaseOrder.PurchaseOrderStatus status,
                                                     String supplierName,
                                                     LocalDateTime startDate,
                                                     LocalDateTime endDate,
                                                     Pageable pageable) {
        Long tenantId = TenantContext.getCurrentTenant();
        return purchaseOrderRepository.searchOrders(tenantId, status, supplierName, startDate, endDate, pageable)
                .map(this::toResponse);
    }
    
    public PurchaseOrderResponse getOrderById(Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        return purchaseOrderRepository.findByIdAndTenantId(id, tenantId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + id));
    }
    
    @Transactional
    public PurchaseOrderResponse createOrder(PurchaseOrderRequest request, Long userId) {
        Long tenantId = TenantContext.getCurrentTenant();
        
        PurchaseOrder order = PurchaseOrder.builder()
                .tenantId(tenantId)
                .supplierName(request.getSupplierName())
                .supplierContact(request.getSupplierContact())
                .expectedDeliveryDate(request.getExpectedDeliveryDate())
                .notes(request.getNotes())
                .status(PurchaseOrder.PurchaseOrderStatus.PENDING)
                .createdBy(userId)
                .lineItems(new ArrayList<>())
                .build();
        
        // Create line items
        for (PurchaseOrderLineItemRequest itemRequest : request.getLineItems()) {
            Product product = productRepository.findByIdAndTenantId(itemRequest.getProductId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + itemRequest.getProductId()));
            
            PurchaseOrderLineItem lineItem = PurchaseOrderLineItem.builder()
                    .purchaseOrder(order)
                    .product(product)
                    .orderedQuantity(itemRequest.getQuantity())
                    .unitCost(itemRequest.getUnitCost())
                    .sellingPrice(itemRequest.getSellingPrice())
                    .receivedQuantity(0)
                    .build();
            
            order.getLineItems().add(lineItem);
        }
        
        return toResponse(purchaseOrderRepository.save(order));
    }
    
    @Transactional
    public PurchaseOrderResponse updateOrder(Long id, PurchaseOrderRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        PurchaseOrder order = purchaseOrderRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + id));
        
        if (order.getStatus() != PurchaseOrder.PurchaseOrderStatus.PENDING) {
            throw new BadRequestException("Can only update pending orders");
        }
        
        order.setSupplierName(request.getSupplierName());
        order.setSupplierContact(request.getSupplierContact());
        order.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        order.setNotes(request.getNotes());
        
        // Clear existing line items and add new ones
        order.getLineItems().clear();
        
        for (PurchaseOrderLineItemRequest itemRequest : request.getLineItems()) {
            Product product = productRepository.findByIdAndTenantId(itemRequest.getProductId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + itemRequest.getProductId()));
            
            PurchaseOrderLineItem lineItem = PurchaseOrderLineItem.builder()
                    .purchaseOrder(order)
                    .product(product)
                    .orderedQuantity(itemRequest.getQuantity())
                    .unitCost(itemRequest.getUnitCost())
                    .sellingPrice(itemRequest.getSellingPrice())
                    .receivedQuantity(0)
                    .build();
            
            order.getLineItems().add(lineItem);
        }
        
        return toResponse(purchaseOrderRepository.save(order));
    }
    
    @Transactional
    public PurchaseOrderResponse receiveOrder(Long id, ReceiveOrderRequest request, Long userId) {
        Long tenantId = TenantContext.getCurrentTenant();
        PurchaseOrder order = purchaseOrderRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + id));
        
        if (order.getStatus() != PurchaseOrder.PurchaseOrderStatus.PENDING) {
            throw new BadRequestException("Can only receive pending orders");
        }

        String supplierName = trimToNull(order.getSupplierName());
        String supplierPhone = trimToNull(order.getSupplierContact());
        if (supplierName == null || supplierPhone == null) {
            throw new BadRequestException("Add the supplier name and phone to this order before receiving stock");
        }

        // Received goods become priced stock batches, linked back to the order's supplier.
        for (ReceiveOrderRequest.ReceiveLineItemRequest itemRequest : request.getLineItems()) {
            PurchaseOrderLineItem lineItem = order.getLineItems().stream()
                    .filter(li -> li.getId().equals(itemRequest.getLineItemId()))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Line item not found: " + itemRequest.getLineItemId()));
            
            int quantityToReceive = itemRequest.getReceivedQuantity() != null
                    ? itemRequest.getReceivedQuantity()
                    : lineItem.getOrderedQuantity();
            if (quantityToReceive < 0) {
                throw new BadRequestException("Received quantity cannot be negative");
            }

            if (quantityToReceive > 0) {
                Product product = lineItem.getProduct();
                BigDecimal sellingPrice = lineItem.getSellingPrice() != null
                        ? lineItem.getSellingPrice()
                        : product.getPrice();
                if (sellingPrice == null || sellingPrice.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BadRequestException(
                            "Set a selling price for " + product.getName() + " before receiving this order");
                }

                productService.restockProduct(product.getId(), RestockRequest.builder()
                        .quantity(quantityToReceive)
                        .price(sellingPrice)
                        .costPrice(lineItem.getUnitCost())
                        .applyToAllStock(false)
                        .note("Purchase order " + order.getReferenceNumber())
                        .supplierName(supplierName)
                        .supplierPhone(supplierPhone)
                        .build(), userId, tenantId);
            }

            lineItem.setReceivedQuantity(quantityToReceive);
        }
        
        order.setStatus(PurchaseOrder.PurchaseOrderStatus.RECEIVED);
        order.setReceivedAt(LocalDateTime.now());
        order.setReceivedBy(userId);
        
        if (request.getNotes() != null) {
            order.setNotes(order.getNotes() == null ? request.getNotes() : order.getNotes() + "\n" + request.getNotes());
        }
        
        return toResponse(purchaseOrderRepository.save(order));
    }
    
    @Transactional
    public PurchaseOrderResponse cancelOrder(Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        PurchaseOrder order = purchaseOrderRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + id));
        
        if (order.getStatus() != PurchaseOrder.PurchaseOrderStatus.PENDING) {
            throw new BadRequestException("Can only cancel pending orders");
        }
        
        order.setStatus(PurchaseOrder.PurchaseOrderStatus.CANCELLED);
        return toResponse(purchaseOrderRepository.save(order));
    }
    
    public long countPendingOrders() {
        Long tenantId = TenantContext.getCurrentTenant();
        return purchaseOrderRepository.countByTenantIdAndStatus(tenantId, PurchaseOrder.PurchaseOrderStatus.PENDING);
    }
    
    private PurchaseOrderResponse toResponse(PurchaseOrder order) {
        PurchaseOrderResponse response = new PurchaseOrderResponse();
        response.setId(order.getId());
        response.setReferenceNumber(order.getReferenceNumber());
        response.setSupplierName(order.getSupplierName());
        response.setSupplierContact(order.getSupplierContact());
        response.setStatus(order.getStatus());
        response.setCreatedAt(order.getCreatedAt());
        response.setExpectedDeliveryDate(order.getExpectedDeliveryDate());
        response.setReceivedAt(order.getReceivedAt());
        response.setNotes(order.getNotes());
        response.setCreatedBy(order.getCreatedBy());
        response.setReceivedBy(order.getReceivedBy());
        
        List<PurchaseOrderLineItemResponse> lineItemResponses = order.getLineItems().stream()
                .map(this::toLineItemResponse)
                .collect(Collectors.toList());
        response.setLineItems(lineItemResponses);
        
        return response;
    }
    
    private PurchaseOrderLineItemResponse toLineItemResponse(PurchaseOrderLineItem item) {
        PurchaseOrderLineItemResponse response = new PurchaseOrderLineItemResponse();
        response.setId(item.getId());
        response.setProductId(item.getProduct().getId());
        response.setProductName(item.getProduct().getName());
        response.setProductSku(item.getProduct().getSku());
        response.setQuantity(item.getOrderedQuantity());
        response.setReceivedQuantity(item.getReceivedQuantity());
        response.setUnitCost(item.getUnitCost());
        response.setSellingPrice(item.getSellingPrice() != null
                ? item.getSellingPrice()
                : item.getProduct().getPrice());
        response.setTotalCost(item.getUnitCost().multiply(BigDecimal.valueOf(item.getOrderedQuantity())));
        return response;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
