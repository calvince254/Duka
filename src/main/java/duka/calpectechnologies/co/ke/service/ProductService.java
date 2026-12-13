package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.BulkRestockRequest;
import duka.calpectechnologies.co.ke.dto.ProductBatchRequest;
import duka.calpectechnologies.co.ke.dto.ProductImageResponse;
import duka.calpectechnologies.co.ke.dto.ProductOnlineRequest;
import duka.calpectechnologies.co.ke.dto.ProductPriceOption;
import duka.calpectechnologies.co.ke.dto.ProductRequest;
import duka.calpectechnologies.co.ke.dto.ProductResponse;
import duka.calpectechnologies.co.ke.dto.RestockRequest;
import duka.calpectechnologies.co.ke.dto.RestockResponse;
import duka.calpectechnologies.co.ke.dto.StockLotResponse;
import duka.calpectechnologies.co.ke.dto.StockMovementResponse;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.QrLabelToken;
import duka.calpectechnologies.co.ke.entity.StockLot;
import duka.calpectechnologies.co.ke.entity.StockMovement;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.StockLotRepository;
import duka.calpectechnologies.co.ke.repository.StockMovementRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductService {

    private final ProductRepository productRepository;
    private final QrCodeTokenService qrCodeTokenService;
    private final QrLabelTokenService qrLabelTokenService;
    private final StockMovementRepository stockMovementRepository;
    private final StockLotRepository stockLotRepository;
    private final UserRepository userRepository;
    private final ReceiptStorageService receiptStorageService;
    private final ProductImageService productImageService;
    private final AuditLogService auditLogService;

    /**
     * Get all active products for a tenant
     */
    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts(Long tenantId) {
        return toResponses(productRepository.findAllByTenantIdAndActiveTrue(tenantId));
    }

    /**
     * Get all products (including inactive) for a tenant - for catalog sync
     */
    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProductsForSync(Long tenantId) {
        return toResponses(productRepository.findAllByTenantId(tenantId));
    }

    /**
     * Get product by ID
     */
    @Transactional(readOnly = true)
    public ProductResponse getProduct(Long productId, Long tenantId) {
        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        return toResponse(product);
    }

    /**
     * Get product by QR token. The token must be valid and belong to the current tenant;
     * other tenants' codes and forged codes resolve to "not found". A price-bound label
     * token returns the product priced at the selling price it was printed with.
     */
    @Transactional(readOnly = true)
    public ProductResponse getProductByQrCode(String qrCode, Long tenantId) {
        if (!qrCodeTokenService.isValid(qrCode, tenantId)) {
            throw new ResourceNotFoundException("Product", "qrCode", "unreadable");
        }
        Product product = productRepository.findByQrCodeValueAndTenantId(qrCode, tenantId)
                .orElse(null);
        if (product != null) {
            return toResponse(product);
        }
        QrLabelToken labelToken = qrLabelTokenService.resolve(qrCode, tenantId);
        if (labelToken == null) {
            throw new ResourceNotFoundException("Product", "qrCode", "unreadable");
        }
        Product labeled = productRepository.findByIdAndTenantId(labelToken.getProductId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "qrCode", "unreadable"));
        // Labels only sell what is on hand at the price they were printed for.
        int remainingAtPrice = qrLabelTokenService.remainingAtPrice(
                tenantId, labeled.getId(), labelToken.getSellingPrice());
        return toResponse(labeled,
                productImageService.listFor(labeled.getTenantId(), labeled.getId()),
                labelToken.getSellingPrice(),
                remainingAtPrice);
    }

    /**
     * Create a new product
     */
    @Transactional
    public ProductResponse createProduct(ProductRequest request, Long tenantId) {
        if (Boolean.TRUE.equals(request.getOnline())) {
            throw new BadRequestException(
                    "Add at least one photo before putting a product on your store");
        }
        String requestedSku = trimToNull(request.getSku());
        String sku;
        if (requestedSku == null) {
            sku = generateUniqueSku(request.getName().trim());
        } else if (productRepository.existsBySku(requestedSku)) {
            throw new BadRequestException("A product with SKU " + requestedSku + " already exists");
        } else {
            sku = requestedSku;
        }

        // Encrypted, tenant-bound QR token
        String qrCodeValue = qrCodeTokenService.createToken(tenantId);

        Product product = Product.builder()
                .tenantId(tenantId)
                .name(request.getName().trim())
                .sku(sku)
                .category(trimToNull(request.getCategory()))
                .type(trimToNull(request.getType()))
                .groupName(trimToNull(request.getGroupName()))
                .variantAttributes(trimToNull(request.getVariantAttributes()))
                .price(request.getPrice() == null ? BigDecimal.ZERO : request.getPrice())
                .costPrice(request.getCostPrice())
                .quantity(0)
                .unit(trimToNull(request.getUnit()))
                .stocked(false)
                .qrCodeValue(qrCodeValue)
                .qrLabeledQty(0)
                .description(trimToNull(request.getDescription()))
                .active(request.getActive() == null || request.getActive())
                .online(Boolean.TRUE.equals(request.getOnline()))
                .build();

        Product savedProduct = productRepository.save(product);
        log.info("Product created: {} (QR: {}) for tenant {}", 
                savedProduct.getName(), savedProduct.getQrCodeValue(), tenantId);
        auditLogService.recordTenantAction("product", savedProduct.getId(), "CREATE",
                "Product " + savedProduct.getName() + " created", null, snapshot(savedProduct));

        return toResponse(savedProduct);
    }

    /**
     * Create one product row per generated variant, grouped under the parent name.
     */
    @Transactional
    public List<ProductResponse> createProductGroup(ProductBatchRequest request, Long tenantId) {
        if (Boolean.TRUE.equals(request.getOnline())) {
            throw new BadRequestException(
                    "Add at least one photo before putting a product on your store");
        }
        String groupName = request.getName().trim();
        Set<String> seenSkus = new HashSet<>();
        List<Product> products = new ArrayList<>();

        for (ProductBatchRequest.Variant variant : request.getVariants()) {
            String label = variant.getLabel().trim();
            String name = label.isEmpty() ? groupName : groupName + " (" + label + ")";

            String requestedSku = trimToNull(variant.getSku());
            String sku;
            if (requestedSku == null) {
                String base = skuBase(label.isEmpty() ? groupName : groupName + "-" + label);
                sku = base;
                int suffix = 2;
                while (productRepository.existsBySku(sku) || !seenSkus.add(sku)) {
                    sku = base + "-" + suffix++;
                }
            } else {
                if (!seenSkus.add(requestedSku.toUpperCase()) || productRepository.existsBySku(requestedSku)) {
                    throw new BadRequestException("A product with SKU " + requestedSku + " already exists");
                }
                sku = requestedSku;
            }

            products.add(Product.builder()
                    .tenantId(tenantId)
                    .name(name)
                    .groupName(groupName)
                    .variantAttributes(label.isEmpty() ? null : label)
                    .sku(sku)
                    .category(trimToNull(request.getCategory()))
                    .price(BigDecimal.ZERO)
                    .quantity(0)
                    .unit(trimToNull(request.getUnit()))
                    .stocked(false)
                    .qrCodeValue(qrCodeTokenService.createToken(tenantId))
                    .qrLabeledQty(0)
                    .description(trimToNull(request.getDescription()))
                    .active(request.getActive() == null || request.getActive())
                    .online(Boolean.TRUE.equals(request.getOnline()))
                    .build());
        }

        List<Product> saved = productRepository.saveAll(products);
        log.info("Created {} variants for product group '{}' for tenant {}",
                saved.size(), groupName, tenantId);
        Map<String, Object> after = new HashMap<>();
        after.put("groupName", groupName);
        after.put("variants", saved.stream().map(Product::getName).toList());
        auditLogService.recordTenantAction("product", null, "CREATE",
                "Product group " + groupName + " created with " + saved.size() + " variants",
                null, after);

        return saved.stream().map(this::toResponse).toList();
    }

    /**
     * Turn an existing simple product into a variant group. The original row
     * becomes the first variant and keeps its stock, photos, prices and QR
     * token; the remaining labels are created as zero-stock variant rows.
     */
    @Transactional
    public List<ProductResponse> addVariantsToProduct(Long productId, List<String> labels, Long tenantId) {
        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        if (trimToNull(product.getGroupName()) != null) {
            throw new BadRequestException("This product already has variants");
        }

        List<String> cleanLabels = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String label : labels) {
            String value = label == null ? "" : label.trim();
            if (value.isEmpty()) {
                throw new BadRequestException("Variant labels cannot be empty");
            }
            if (!seen.add(value.toLowerCase(Locale.ROOT))) {
                throw new BadRequestException("Duplicate variant label: " + value);
            }
            cleanLabels.add(value);
        }
        if (cleanLabels.isEmpty()) {
            throw new BadRequestException("Add at least one variant label");
        }

        String groupName = product.getName().trim();
        Map<String, Object> before = snapshot(product);

        List<Product> created = new ArrayList<>();
        for (int i = 1; i < cleanLabels.size(); i++) {
            String label = cleanLabels.get(i);
            String base = skuBase(groupName + "-" + label);
            String sku = base;
            int suffix = 2;
            while (productRepository.existsBySku(sku)) {
                sku = base + "-" + suffix++;
            }
            created.add(Product.builder()
                    .tenantId(tenantId)
                    .name(groupName + " (" + label + ")")
                    .groupName(groupName)
                    .variantAttributes(label)
                    .sku(sku)
                    .category(product.getCategory())
                    .type(product.getType())
                    .price(BigDecimal.ZERO)
                    .quantity(0)
                    .unit(product.getUnit())
                    .stocked(false)
                    .qrCodeValue(qrCodeTokenService.createToken(tenantId))
                    .qrLabeledQty(0)
                    .description(product.getDescription())
                    .active(product.getActive())
                    .online(false)
                    .build());
        }

        String firstLabel = cleanLabels.get(0);
        product.setGroupName(groupName);
        product.setVariantAttributes(firstLabel);
        product.setName(groupName + " (" + firstLabel + ")");

        List<Product> saved = new ArrayList<>();
        saved.add(productRepository.save(product));
        saved.addAll(productRepository.saveAll(created));

        Map<String, Object> after = new HashMap<>();
        after.put("groupName", groupName);
        after.put("variants", saved.stream().map(Product::getName).toList());
        auditLogService.recordTenantAction("product", productId, "UPDATE",
                "Product " + groupName + " converted to a variant group", before, after);
        log.info("Converted product {} into group '{}' with {} variants for tenant {}",
                productId, groupName, saved.size(), tenantId);

        return saved.stream().map(this::toResponse).toList();
    }

    /**
     * Update a product
     */
    @Transactional
    public ProductResponse updateProduct(Long productId, ProductRequest request, Long tenantId) {
        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        Map<String, Object> before = snapshot(product);

        String requestedSku = trimToNull(request.getSku());
        String sku = requestedSku == null ? product.getSku() : requestedSku;
        if (!sku.equalsIgnoreCase(product.getSku())
                && productRepository.existsBySkuAndIdNot(sku, productId)) {
            throw new BadRequestException("A product with SKU " + sku + " already exists");
        }

        product.setName(request.getName().trim());
        product.setSku(sku);
        product.setCategory(trimToNull(request.getCategory()));
        if (request.getType() != null) {
            product.setType(trimToNull(request.getType()));
        }
        if (request.getGroupName() != null) {
            product.setGroupName(trimToNull(request.getGroupName()));
        }
        if (request.getVariantAttributes() != null) {
            product.setVariantAttributes(trimToNull(request.getVariantAttributes()));
        }
        if (request.getUnit() != null) {
            product.setUnit(trimToNull(request.getUnit()));
        }
        // Price and cost are owned by Inventory restocking; only change them when supplied.
        // Changing the price directly would strand open batches at a price nobody can sell.
        if (request.getPrice() != null) {
            if (product.getPrice() == null || request.getPrice().compareTo(product.getPrice()) != 0) {
                long openUnits = stockLotRepository.sumRemaining(tenantId, product.getId());
                if (openUnits > 0) {
                    throw new BadRequestException(
                            "Change the selling price from Inventory restock so every open batch keeps a sellable price.");
                }
            }
            product.setPrice(request.getPrice());
        }
        if (request.getCostPrice() != null) {
            product.setCostPrice(request.getCostPrice());
        }
        applyWholesale(
                product,
                request.getAllowWholesale(),
                request.getWholesaleMinQty(),
                request.getWholesalePrice(),
                request.getPrice() != null ? request.getPrice() : product.getPrice()
        );
        product.setDescription(trimToNull(request.getDescription()));
        if (request.getActive() != null) {
            product.setActive(request.getActive());
        }
        if (Boolean.TRUE.equals(request.getOnline())
                && !Boolean.TRUE.equals(product.getOnline())
                && productImageService.listFor(tenantId, product.getId()).isEmpty()) {
            throw new BadRequestException(
                    "Add at least one photo before putting " + product.getName() + " on your store");
        }
        if (request.getOnline() != null) {
            product.setOnline(request.getOnline());
        }

        Product savedProduct = productRepository.save(product);
        log.info("Product updated: {} for tenant {}", savedProduct.getName(), tenantId);
        auditLogService.recordTenantAction("product", savedProduct.getId(), "UPDATE",
                "Product " + savedProduct.getName() + " updated", before, snapshot(savedProduct));

        return toResponse(savedProduct);
    }

    /**
     * Publish or unpublish a product on the public store. When the product has
     * variants, variantIds selects exactly which variants go online; an omitted
     * list applies the state to the whole product.
     */
    @Transactional
    public List<ProductResponse> setOnline(Long productId, ProductOnlineRequest request, Long tenantId) {
        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        boolean online = Boolean.TRUE.equals(request.getOnline());

        String groupName = trimToNull(product.getGroupName());
        List<Product> family = groupName == null
                ? List.of(product)
                : productRepository.findAllByTenantIdAndGroupName(tenantId, groupName);

        Set<Long> selected = request.getVariantIds() == null
                ? null : new HashSet<>(request.getVariantIds());
        if (online && selected != null && !selected.isEmpty()) {
            Set<Long> familyIds = family.stream().map(Product::getId).collect(Collectors.toSet());
            if (!familyIds.containsAll(selected)) {
                throw new BadRequestException("Selected variants do not belong to this product");
            }
        }

        if (online) {
            boolean familyHasPhoto = family.stream()
                    .anyMatch(member -> !productImageService.listFor(tenantId, member.getId()).isEmpty());
            if (!familyHasPhoto) {
                throw new BadRequestException("Add at least one photo before publishing: "
                        + product.getName());
            }
        }

        for (Product member : family) {
            boolean memberOnline = online && (selected == null || selected.contains(member.getId()));
            member.setOnline(memberOnline);
        }
        List<Product> saved = productRepository.saveAll(family);

        Map<String, Object> after = new HashMap<>();
        after.put("online", online);
        after.put("variants", saved.stream()
                .filter(member -> Boolean.TRUE.equals(member.getOnline()))
                .map(Product::getName)
                .toList());
        auditLogService.recordTenantAction("product", productId, "UPDATE",
                online ? "Product " + product.getName() + " published online"
                        : "Product " + product.getName() + " taken offline",
                Map.of("online", false), after);
        log.info("Online={} set for product {} ({} rows) for tenant {}",
                online, product.getName(), saved.size(), tenantId);
        return saved.stream().map(this::toResponse).toList();
    }

    /**
     * Delete (deactivate) a product
     */
    @Transactional
    public void deleteProduct(Long productId, Long tenantId) {
        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));

        product.setActive(false);
        productRepository.save(product);
        log.info("Product deactivated: {} for tenant {}", product.getName(), tenantId);
        auditLogService.recordTenantAction("product", product.getId(), "DELETE",
                "Product " + product.getName() + " deactivated",
                Map.of("active", true), Map.of("active", false));
    }

    /**
     * Update stock quantity by delta (for sync)
     */
    @Transactional
    public void updateStockDelta(Long productId, Long tenantId, Integer delta) {
        int updated = productRepository.updateStockDelta(productId, tenantId, delta);
        if (updated == 0) {
            throw new ResourceNotFoundException("Product", "id", productId);
        }
        Product product = productRepository.findByIdAndTenantId(productId, tenantId).orElse(null);
        if (product != null) {
            int labeled = product.getQrLabeledQty() == null ? 0 : product.getQrLabeledQty();
            if (labeled > product.getQuantity()) {
                product.setQrLabeledQty(product.getQuantity());
                productRepository.save(product);
            }
        }
        log.info("Stock updated for product {}: delta {}", productId, delta);
    }

    /**
     * Mark all units of a product as having QR labels generated
     */
    @Transactional
    public void markQrLabelsGenerated(Long productId, Long tenantId, Integer quantity) {
        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        product.setQrLabeledQty(quantity);
        productRepository.save(product);
    }

    /**
     * Reset generated QR label count so all units can be reprinted
     */
    @Transactional
    public void resetQrLabels(Long productId, Long tenantId) {
        markQrLabelsGenerated(productId, tenantId, 0);
    }

    /**
     * Get low stock products
     */
    @Transactional(readOnly = true)
    public List<ProductResponse> getLowStockProducts(Long tenantId, Integer threshold) {
        return toResponses(productRepository.findLowStockProducts(tenantId, threshold));
    }

    /**
     * Search products by name
     */
    @Transactional(readOnly = true)
    public List<ProductResponse> searchProducts(Long tenantId, String search) {
        return toResponses(productRepository.searchByName(tenantId, search));
    }

    /**
     * Get distinct categories
     */
    @Transactional(readOnly = true)
    public List<String> getCategories(Long tenantId) {
        return productRepository.findDistinctCategoriesByTenantId(tenantId);
    }

    /**
     * Inventory lists only products that have been restocked at least once.
     */
    @Transactional(readOnly = true)
    public List<ProductResponse> getInventoryProducts(Long tenantId) {
        return toResponses(
                productRepository.findAllByTenantIdAndActiveTrueAndStockedTrueOrderByNameAsc(tenantId));
    }

    /**
     * Add received stock to a product and record the restock in its history.
     */
    @Transactional
    public RestockResponse restockProduct(Long productId, RestockRequest request, Long userId, Long tenantId) {
        // Lock the row so a concurrent sale cannot read stale stock mid-restock.
        Product product = productRepository.findForUpdate(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        if (!product.isActive()) {
            throw new BadRequestException("Inactive products cannot be restocked");
        }

        int previousStock = product.getQuantity() == null ? 0 : product.getQuantity();
        boolean applyToAllStock = Boolean.TRUE.equals(request.getApplyToAllStock());
        if (request.getPrice() != null) {
            if (request.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BadRequestException("Selling price must be greater than 0");
            }
            // Open batches keep their own price unless the user chose to apply
            // the new price to all stock. The catalog price follows the newest
            // batch only when no unbatched legacy stock would be repriced.
            int legacyUnits = Math.max(0, previousStock
                    - (int) Math.min(stockLotRepository.sumRemaining(tenantId, product.getId()),
                            previousStock));
            if (applyToAllStock || legacyUnits == 0) {
                product.setPrice(request.getPrice());
            }
        }
        if (request.getCostPrice() != null) {
            if (request.getCostPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new BadRequestException("Cost price cannot be negative");
            }
            product.setCostPrice(request.getCostPrice());
        }
        if (product.getPrice() == null || product.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Set a selling price before restocking this product");
        }
        applyWholesaleSettings(product, request);

        int added = request.getQuantity();
        int newStock = previousStock + added;

        String supplierName = trimToNull(request.getSupplierName());
        String supplierPhone = trimToNull(request.getSupplierPhone());
        String receiptPath = trimToNull(request.getReceiptPath());
        if ((supplierName != null || supplierPhone != null || receiptPath != null)
                && (supplierName == null || supplierPhone == null)) {
            throw new BadRequestException("Seller name and phone are required when adding seller details");
        }
        if (receiptPath != null && !receiptStorageService.exists(receiptPath, tenantId)) {
            throw new BadRequestException("Receipt not found. Upload the receipt again.");
        }

        product.setQuantity(newStock);
        product.setStocked(true);
        productRepository.save(product);

        String userName = userId == null ? null : userRepository.findByIdAndTenantId(userId, tenantId)
                .map(User::getName)
                .orElse(null);

        // Every restock records its own batch: what was paid per unit and the price it sells at.
        stockLotRepository.save(StockLot.builder()
                .tenantId(tenantId)
                .productId(product.getId())
                .quantityReceived(added)
                .quantityRemaining(added)
                .unitCost(request.getCostPrice())
                .sellingPrice(request.getPrice())
                .note(request.getNote())
                .supplierName(supplierName)
                .supplierPhone(supplierPhone)
                .receiptPath(receiptPath)
                .createdBy(userName)
                .build());

        // Reprice open batches only when the user explicitly chose to apply the
        // new price to all stock; otherwise each batch keeps its own price.
        if (applyToAllStock) {
            stockLotRepository.repriceOpenLots(tenantId, product.getId(), request.getPrice());
        }

        StockMovement movement = StockMovement.builder()
                .tenantId(tenantId)
                .productId(product.getId())
                .quantity(added)
                .previousStock(previousStock)
                .newStock(newStock)
                .source("RESTOCK")
                .note(request.getNote())
                .createdBy(userName)
                .build();
        stockMovementRepository.save(movement);

        log.info("Restocked {} (+{}): {} -> {} for tenant {}",
                product.getName(), added, previousStock, newStock, tenantId);
        Map<String, Object> after = new HashMap<>();
        after.put("quantity", newStock);
        after.put("added", added);
        after.put("price", product.getPrice());
        after.put("costPrice", product.getCostPrice());
        after.put("supplierName", supplierName);
        auditLogService.recordTenantAction("product", product.getId(), "RESTOCK",
                "Restocked " + product.getName() + " +" + added + " (" + previousStock + " -> " + newStock + ")",
                Map.of("quantity", previousStock), after);

        return RestockResponse.builder()
                .product(toResponse(product))
                .movement(toMovementResponse(movement))
                .build();
    }

    /**
     * Applies the optional wholesale settings sent with a restock. A null flag
     * leaves the product's current setting unchanged.
     */
    private void applyWholesaleSettings(Product product, RestockRequest request) {
        applyWholesale(
                product,
                request.getAllowWholesale(),
                request.getWholesaleMinQty(),
                request.getWholesalePrice(),
                request.getPrice() != null ? request.getPrice() : product.getPrice()
        );
    }

    /**
     * Shared wholesale rule for restocks and product edits. A null [allow]
     * leaves the product's current setting unchanged; false clears it.
     */
    private void applyWholesale(
            Product product,
            Boolean allow,
            Integer minQty,
            BigDecimal wholesalePrice,
            BigDecimal retailPrice
    ) {
        if (allow == null) {
            return;
        }
        if (!allow) {
            product.setWholesaleEnabled(false);
            product.setWholesaleMinQty(null);
            product.setWholesalePrice(null);
            return;
        }
        if (minQty == null || minQty < 2) {
            throw new BadRequestException("Wholesale minimum quantity must be at least 2");
        }
        if (wholesalePrice == null || wholesalePrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Wholesale price must be greater than 0");
        }
        if (retailPrice != null && wholesalePrice.compareTo(retailPrice) >= 0) {
            throw new BadRequestException("Wholesale price must be lower than the selling price");
        }
        product.setWholesaleEnabled(true);
        product.setWholesaleMinQty(minQty);
        product.setWholesalePrice(wholesalePrice);
    }

    @Transactional
    public List<RestockResponse> restockProducts(BulkRestockRequest request, Long userId, Long tenantId) {
        // Lock products in ascending id order so two bulk restocks cannot deadlock.
        List<BulkRestockRequest.Item> ordered = request.getItems().stream()
                .sorted(java.util.Comparator.comparing(BulkRestockRequest.Item::getProductId))
                .toList();
        Map<Long, RestockResponse> byProduct = new LinkedHashMap<>();
        for (BulkRestockRequest.Item item : ordered) {
            RestockRequest single = RestockRequest.builder()
                    .quantity(item.getQuantity())
                    .price(item.getPrice())
                    .costPrice(item.getCostPrice())
                    .applyToAllStock(item.getApplyToAllStock())
                    .allowWholesale(item.getAllowWholesale())
                    .wholesaleMinQty(item.getWholesaleMinQty())
                    .wholesalePrice(item.getWholesalePrice())
                    .note(request.getNote())
                    .supplierName(request.getSupplierName())
                    .supplierPhone(request.getSupplierPhone())
                    .receiptPath(request.getReceiptPath())
                    .build();
            byProduct.put(item.getProductId(),
                    restockProduct(item.getProductId(), single, userId, tenantId));
        }
        List<RestockResponse> responses = new ArrayList<>();
        for (BulkRestockRequest.Item item : request.getItems()) {
            RestockResponse response = byProduct.get(item.getProductId());
            if (response != null) {
                responses.add(response);
            }
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public List<StockMovementResponse> getStockHistory(Long productId, Long tenantId, int limit) {
        productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        int pageSize = Math.max(1, Math.min(limit, 50));
        return stockMovementRepository
                .findByTenantIdAndProductIdOrderByCreatedAtDesc(tenantId, productId, PageRequest.of(0, pageSize))
                .stream()
                .map(this::toMovementResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StockLotResponse> getOpenStockLots(List<Long> productIds, Long tenantId) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        List<Long> ids = productIds.stream().distinct().limit(200).toList();
        return stockLotRepository
                .findByTenantIdAndProductIdInAndQuantityRemainingGreaterThanOrderByCreatedAtAscIdAsc(
                        tenantId, ids, 0)
                .stream()
                .map(this::toLotResponse)
                .toList();
    }

    private StockLotResponse toLotResponse(StockLot lot) {
        return StockLotResponse.builder()
                .id(lot.getId())
                .productId(lot.getProductId())
                .quantityReceived(lot.getQuantityReceived())
                .quantityRemaining(lot.getQuantityRemaining())
                .unitCost(lot.getUnitCost())
                .sellingPrice(lot.getSellingPrice())
                .note(lot.getNote())
                .supplierName(lot.getSupplierName())
                .supplierPhone(lot.getSupplierPhone())
                .receiptPath(lot.getReceiptPath())
                .createdBy(lot.getCreatedBy())
                .createdAt(lot.getCreatedAt())
                .build();
    }

    private StockMovementResponse toMovementResponse(StockMovement movement) {
        return StockMovementResponse.builder()
                .id(movement.getId())
                .productId(movement.getProductId())
                .quantity(movement.getQuantity())
                .previousStock(movement.getPreviousStock())
                .newStock(movement.getNewStock())
                .source(movement.getSource())
                .note(movement.getNote())
                .createdBy(movement.getCreatedBy())
                .createdAt(movement.getCreatedAt())
                .build();
    }

    private ProductResponse toResponse(Product product) {
        return toResponse(product,
                productImageService.listFor(product.getTenantId(), product.getId()),
                null, null);
    }

    /** Batch variant: loads photos and open batches for all products in two queries. */
    private List<ProductResponse> toResponses(List<Product> products) {
        if (products.isEmpty()) {
            return List.of();
        }
        Long tenantId = products.get(0).getTenantId();
        List<Long> ids = products.stream().map(Product::getId).toList();
        var imagesByProduct = productImageService.listForAll(tenantId, ids);
        Map<Long, List<StockLot>> lotsByProduct = stockLotRepository
                .findByTenantIdAndProductIdInAndQuantityRemainingGreaterThanOrderByCreatedAtAscIdAsc(
                        tenantId, ids, 0)
                .stream()
                .collect(Collectors.groupingBy(StockLot::getProductId));
        return products.stream()
                .map(product -> toResponse(product,
                        imagesByProduct.getOrDefault(product.getId(), List.of()),
                        null, null, lotsByProduct.getOrDefault(product.getId(), List.of())))
                .toList();
    }

    private ProductResponse toResponse(Product product, List<ProductImageResponse> images,
                                       BigDecimal priceOverride) {
        return toResponse(product, images, priceOverride, null);
    }

    private ProductResponse toResponse(Product product, List<ProductImageResponse> images,
                                       BigDecimal priceOverride, Integer quantityOverride) {
        List<StockLot> lots = stockLotRepository
                .findByTenantIdAndProductIdAndQuantityRemainingGreaterThanOrderByCreatedAtAscIdAsc(
                        product.getTenantId(), product.getId(), 0);
        return toResponse(product, images, priceOverride, quantityOverride, lots);
    }

    private ProductResponse toResponse(Product product, List<ProductImageResponse> images,
                                       BigDecimal priceOverride, Integer quantityOverride,
                                       List<StockLot> openLots) {
        List<ProductPriceOption> options = priceOverride != null
                ? List.of(new ProductPriceOption(priceOverride,
                        quantityOverride != null ? quantityOverride : 0))
                : priceOptions(product, openLots);
        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .sku(product.getSku())
                .category(product.getCategory())
                .type(product.getType())
                .groupName(product.getGroupName())
                .variantAttributes(product.getVariantAttributes())
                .price(priceOverride != null ? priceOverride : product.getPrice())
                .costPrice(product.getCostPrice())
                .wholesaleEnabled(product.isWholesaleEnabled())
                .wholesaleMinQty(product.getWholesaleMinQty())
                .wholesalePrice(product.getWholesalePrice())
                .quantity(quantityOverride != null ? quantityOverride : product.getQuantity())
                .unit(product.getUnit())
                .stocked(Boolean.TRUE.equals(product.getStocked()))
                .qrCodeValue(product.getQrCodeValue())
                .qrLabeledQty(product.getQrLabeledQty())
                .description(product.getDescription())
                .active(product.getActive())
                .online(Boolean.TRUE.equals(product.getOnline()))
                .images(images)
                .priceOptions(options)
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }

    /**
     * Stock still on hand per selling price. Batches keep the price they were
     * restocked at; units that predate batches count at the catalog price.
     */
    private List<ProductPriceOption> priceOptions(Product product, List<StockLot> openLots) {
        Map<BigDecimal, Integer> byPrice = new LinkedHashMap<>();
        int batchedUnits = 0;
        for (StockLot lot : openLots) {
            if (lot.getSellingPrice() == null || lot.getQuantityRemaining() == null) {
                continue;
            }
            byPrice.merge(lot.getSellingPrice(), lot.getQuantityRemaining(), Integer::sum);
            batchedUnits += lot.getQuantityRemaining();
        }
        int onHand = product.getQuantity() == null ? 0 : product.getQuantity();
        int legacyUnits = Math.max(0, onHand - Math.min(batchedUnits, onHand));
        if (legacyUnits > 0 && product.getPrice() != null) {
            byPrice.merge(product.getPrice(), legacyUnits, Integer::sum);
        }
        return byPrice.entrySet().stream()
                .filter(entry -> entry.getValue() > 0)
                .map(entry -> new ProductPriceOption(entry.getKey(), entry.getValue()))
                .toList();
    }

    private Map<String, Object> snapshot(Product product) {
        Map<String, Object> map = new HashMap<>();
        map.put("name", product.getName());
        map.put("sku", product.getSku());
        map.put("category", product.getCategory());
        map.put("type", product.getType());
        map.put("groupName", product.getGroupName());
        map.put("variantAttributes", product.getVariantAttributes());
        map.put("price", product.getPrice());
        map.put("costPrice", product.getCostPrice());
        map.put("quantity", product.getQuantity());
        map.put("unit", product.getUnit());
        map.put("description", product.getDescription());
        map.put("active", product.isActive());
        map.put("online", Boolean.TRUE.equals(product.getOnline()));
        map.put("wholesaleEnabled", product.isWholesaleEnabled());
        map.put("wholesaleMinQty", product.getWholesaleMinQty());
        map.put("wholesalePrice", product.getWholesalePrice());
        return map;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String generateUniqueSku(String name) {
        String base = skuBase(name);
        String sku = base;
        int suffix = 2;
        while (productRepository.existsBySku(sku)) {
            sku = base + "-" + suffix++;
        }
        return sku;
    }

    private static String skuBase(String value) {
        String upper = value == null ? "" : value.toUpperCase(Locale.ROOT);
        String cleaned = upper.replaceAll("[^A-Z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (cleaned.isEmpty()) {
            cleaned = "SKU";
        }
        return cleaned.length() > 30 ? cleaned.substring(0, 30) : cleaned;
    }
}
