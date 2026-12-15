package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.ProductImageResponse;
import duka.calpectechnologies.co.ke.dto.StoreDirectoryProductDetailResponse;
import duka.calpectechnologies.co.ke.dto.StoreDirectoryProductResponse;
import duka.calpectechnologies.co.ke.dto.StoreInfoResponse;
import duka.calpectechnologies.co.ke.dto.StoreProductDetailResponse;
import duka.calpectechnologies.co.ke.dto.StoreProductResponse;
import duka.calpectechnologies.co.ke.dto.StoreVariantResponse;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.SaleRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.util.BusinessTypes;
import duka.calpectechnologies.co.ke.util.ShopLocations;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read-only public storefront. Every lookup starts from the business slug in the
 * URL and is scoped to that single tenant, so no authenticated context is needed
 * and no product from another business can be returned.
 */
@Service
@RequiredArgsConstructor
public class StoreService {

    private final TenantRepository tenantRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final ProductRepository productRepository;
    private final ProductImageService productImageService;
    private final SaleRepository saleRepository;
    private final StoreTokenService storeTokenService;
    private final UserRepository userRepository;
    private final AvatarStorageService avatarStorageService;

    @Transactional(readOnly = true)
    public StoreInfoResponse getInfo(String slug) {
        return buildInfo(resolveTenant(slug));
    }

    /** Every active shop, using the same public profile as its own storefront. */
    @Transactional(readOnly = true)
    public List<StoreInfoResponse> getDirectory() {
        return tenantRepository.findAll().stream()
                .filter(Tenant::isActive)
                .map(this::buildInfo)
                .sorted(Comparator.comparing(
                        (StoreInfoResponse info) -> info.getBusinessName() == null
                                ? "" : info.getBusinessName(),
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private StoreInfoResponse buildInfo(Tenant tenant) {
        TenantSettings settings = tenantSettingsRepository.findByTenantId(tenant.getId()).orElse(null);
        List<Product> online = onlineProducts(tenant.getId());
        List<String> categories = online.stream()
                .map(Product::getCategory)
                .filter(category -> category != null && !category.isBlank())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        return StoreInfoResponse.builder()
                .businessName(businessName(tenant, settings))
                .slug(publicSlug(tenant))
                .currency(settings != null && settings.getCurrency() != null && !settings.getCurrency().isBlank()
                        ? settings.getCurrency() : "KES")
                .address(settings == null ? null : blankToNull(settings.getBusinessAddress()))
                .locations(settings == null ? List.of() : ShopLocations.read(settings.getBusinessLocations()))
                .phone(firstNonBlank(
                        settings == null ? null : settings.getBusinessPhone(),
                        tenant.getContactPhone()))
                .email(firstNonBlank(
                        settings == null ? null : settings.getBusinessEmail(),
                        tenant.getContactEmail()))
                .avatarUrl(ownerAvatarUrl(tenant.getId()))
                .categories(categories)
                .businessTypes(settings == null ? List.of() : BusinessTypes.read(settings.getBusinessTypes()))
                .productCount(families(online).size())
                .build();
    }

    private String publicSlug(Tenant tenant) {
        return tenant.getStoreCode() != null && !tenant.getStoreCode().isBlank()
                ? tenant.getStoreCode()
                : storeTokenService.create(tenant.getId());
    }

    /**
     * Public product search across every active shop. Used by the directory's
     * "Find a product" mode; each result carries its vendor so the card can
     * link to that shop's product page and cart.
     */
    @Transactional(readOnly = true)
    public List<StoreDirectoryProductResponse> searchDirectoryProducts(String search, String type) {
        String term = search == null ? "" : search.trim().toLowerCase();
        String typeFilter = type == null ? "" : type.trim();

        Map<Long, Tenant> tenants = tenantRepository.findAll().stream()
                .filter(Tenant::isActive)
                .collect(Collectors.toMap(Tenant::getId, tenant -> tenant, (first, second) -> first));
        Map<Long, TenantSettings> settingsByTenant = tenantSettingsRepository.findAll().stream()
                .collect(Collectors.toMap(TenantSettings::getTenantId, settings -> settings,
                        (first, second) -> first));
        Map<Long, List<Product>> onlineByTenant = productRepository.findAllByActiveTrueAndOnlineTrue()
                .stream()
                .filter(product -> tenants.containsKey(product.getTenantId()))
                .collect(Collectors.groupingBy(Product::getTenantId, LinkedHashMap::new, Collectors.toList()));

        List<StoreDirectoryProductResponse> results = new ArrayList<>();
        for (Map.Entry<Long, List<Product>> entry : onlineByTenant.entrySet()) {
            Tenant tenant = tenants.get(entry.getKey());
            TenantSettings settings = settingsByTenant.get(entry.getKey());
            List<String> businessTypes = settings == null
                    ? List.of() : BusinessTypes.read(settings.getBusinessTypes());
            boolean typeMatch = typeFilter.isEmpty() || businessTypes.stream()
                    .anyMatch(candidate -> candidate.equalsIgnoreCase(typeFilter));
            if (!typeMatch) {
                continue;
            }
            Map<Long, List<ProductImageResponse>> imagesByProduct = imagesFor(entry.getKey(), entry.getValue());
            for (Family family : families(entry.getValue())) {
                StoreProductResponse product = toStoreProduct(family, imagesByProduct);
                if (!term.isEmpty() && !matchesTerm(product, term)) {
                    continue;
                }
                results.add(StoreDirectoryProductResponse.builder()
                        .businessName(businessName(tenant, settings))
                        .slug(publicSlug(tenant))
                        .businessTypes(businessTypes)
                        .product(product)
                        .build());
            }
        }

        results.sort(Comparator
                .comparing((StoreDirectoryProductResponse row) -> row.getProduct().getName(),
                        String.CASE_INSENSITIVE_ORDER)
                .thenComparing(StoreDirectoryProductResponse::getBusinessName, String.CASE_INSENSITIVE_ORDER));
        return results.size() > 200 ? results.subList(0, 200) : results;
    }

    private static boolean matchesTerm(StoreProductResponse product, String term) {
        List<String> haystack = new ArrayList<>();
        haystack.add(product.getName());
        haystack.add(product.getCategory());
        haystack.add(product.getDescription());
        product.getVariants().forEach(variant -> haystack.add(variant.getLabel()));
        return haystack.stream()
                .filter(value -> value != null && !value.isBlank())
                .anyMatch(value -> value.toLowerCase().contains(term));
    }

    /**
     * A product opened from the general directory: the item stays in the
     * cross-shop context, and its suggestions are gathered from every active
     * shop. Opening the vendor's own storefront happens only from its CTA.
     */
    @Transactional(readOnly = true)
    public StoreDirectoryProductDetailResponse getDirectoryProduct(String slug, String productName) {
        Tenant tenant = resolveTenant(slug);
        TenantSettings settings = tenantSettingsRepository.findByTenantId(tenant.getId()).orElse(null);
        List<Product> online = onlineProducts(tenant.getId());
        Map<Long, List<ProductImageResponse>> imagesByProduct = imagesFor(tenant.getId(), online);
        List<StoreProductResponse> all = families(online).stream()
                .map(family -> toStoreProduct(family, imagesByProduct))
                .toList();

        StoreProductResponse current = findFamily(all, productName);
        if (current == null) {
            throw new ResourceNotFoundException("Store product", "name", productName);
        }

        List<String> businessTypes = settings == null
                ? List.of() : BusinessTypes.read(settings.getBusinessTypes());
        StoreDirectoryProductResponse product = StoreDirectoryProductResponse.builder()
                .businessName(businessName(tenant, settings))
                .slug(publicSlug(tenant))
                .businessTypes(businessTypes)
                .product(current)
                .build();

        String currentSlug = product.getSlug();
        List<StoreDirectoryProductResponse> others = searchDirectoryProducts(null, null).stream()
                .filter(row -> !(row.getSlug().equalsIgnoreCase(currentSlug)
                        && row.getProduct().getId().equals(current.getId())))
                .toList();
        String category = current.getCategory();
        List<StoreDirectoryProductResponse> related = others.stream()
                .filter(row -> category != null && !category.isBlank()
                        && category.equalsIgnoreCase(row.getProduct().getCategory()))
                .limit(8)
                .toList();
        if (related.isEmpty()) {
            related = others.stream().limit(8).toList();
        }

        return StoreDirectoryProductDetailResponse.builder()
                .product(product)
                .related(related)
                .topSelling(directoryTopSelling(others))
                .build();
    }

    /** Platform-wide popular items among these directory rows, ranked by units sold. */
    private List<StoreDirectoryProductResponse> directoryTopSelling(
            List<StoreDirectoryProductResponse> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, String> familyByVariant = new HashMap<>();
        Map<String, StoreDirectoryProductResponse> rowByFamily = new HashMap<>();
        for (StoreDirectoryProductResponse row : rows) {
            String key = row.getSlug() + ":" + row.getProduct().getId();
            rowByFamily.put(key, row);
            for (StoreVariantResponse variant : row.getProduct().getVariants()) {
                familyByVariant.put(variant.getId(), key);
            }
        }
        Map<String, Integer> soldByFamily = new HashMap<>();
        List<Object[]> sold = saleRepository.findTopSellingProductsGlobal(
                LocalDateTime.now().minusYears(10), PageRequest.of(0, 500));
        for (Object[] entry : sold) {
            Long productId = (Long) entry[0];
            String key = productId == null ? null : familyByVariant.get(productId);
            if (key == null) {
                continue;
            }
            soldByFamily.merge(key, ((Number) entry[1]).intValue(), Integer::sum);
        }
        return soldByFamily.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(8)
                .map(entry -> rowByFamily.get(entry.getKey()))
                .filter(Objects::nonNull)
                .toList();
    }

    private static StoreProductResponse findFamily(List<StoreProductResponse> products, String productName) {
        if (productName == null || productName.isBlank()) {
            return null;
        }
        String wanted = productSlug(productName);
        StoreProductResponse byName = products.stream()
                .filter(product -> productSlug(product.getName()).equals(wanted))
                .findFirst()
                .orElse(null);
        if (byName != null) {
            return byName;
        }
        // Old numeric links keep working.
        if (productName.matches("\\d+")) {
            Long id = Long.valueOf(productName);
            return products.stream()
                    .filter(product -> product.getId().equals(id))
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }

    /** Same URL-safe spelling the storefront uses for product links. */
    private static String productSlug(String name) {
        String normalized = java.text.Normalizer.normalize(name == null ? "" : name,
                        java.text.Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        return normalized.isEmpty() ? "product" : normalized;
    }

    @Transactional(readOnly = true)
    public List<StoreProductResponse> getProducts(String slug) {
        Tenant tenant = resolveTenant(slug);
        return buildStoreProducts(tenant.getId());
    }

    @Transactional(readOnly = true)
    public StoreProductDetailResponse getProduct(String slug, Long productId) {
        Tenant tenant = resolveTenant(slug);
        Product product = productRepository.findByIdAndTenantId(productId, tenant.getId())
                .filter(Product::isActive)
                .filter(candidate -> Boolean.TRUE.equals(candidate.getOnline()))
                .orElseThrow(() -> new ResourceNotFoundException("Store product", "id", productId));

        List<Product> online = onlineProducts(tenant.getId());
        Map<Long, List<ProductImageResponse>> imagesByProduct = imagesFor(tenant.getId(), online);
        List<StoreProductResponse> all = families(online).stream()
                .map(family -> toStoreProduct(family, imagesByProduct))
                .sorted(Comparator.comparing(StoreProductResponse::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();

        String key = familyKey(product);
        StoreProductResponse current = all.stream()
                .filter(item -> key.equals(familyKeyById(online, item.getId())))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Store product", "id", productId));

        String category = current.getCategory();
        List<StoreProductResponse> related = all.stream()
                .filter(item -> !Objects.equals(item.getId(), current.getId()))
                .filter(item -> category != null && !category.isBlank()
                        && category.equalsIgnoreCase(item.getCategory()))
                .limit(8)
                .toList();

        return StoreProductDetailResponse.builder()
                .product(current)
                .related(related)
                .topSelling(topSelling(tenant.getId(), all, current.getId()))
                .build();
    }

    @Transactional(readOnly = true)
    public List<StoreProductResponse> getTopSelling(String slug, int limit) {
        Tenant tenant = resolveTenant(slug);
        int capped = Math.min(Math.max(limit, 1), 10);
        List<Product> online = onlineProducts(tenant.getId());
        Map<Long, List<ProductImageResponse>> imagesByProduct = imagesFor(tenant.getId(), online);
        List<StoreProductResponse> all = families(online).stream()
                .map(family -> toStoreProduct(family, imagesByProduct))
                .sorted(Comparator.comparing(StoreProductResponse::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return rankTopSelling(tenant.getId(), all, null, capped, true);
    }

    private List<StoreProductResponse> topSelling(
            Long tenantId, List<StoreProductResponse> all, Long currentId) {
        return rankTopSelling(tenantId, all, currentId, 8, false);
    }

    private List<StoreProductResponse> rankTopSelling(
            Long tenantId, List<StoreProductResponse> all, Long excludeId, int limit, boolean fillWithRest) {
        Map<Long, Integer> soldByFamily = soldCounts(tenantId, all);
        List<StoreProductResponse> ranked = all.stream()
                .filter(item -> !Objects.equals(item.getId(), excludeId))
                .filter(item -> soldByFamily.containsKey(item.getId()))
                .sorted(Comparator
                        .comparingInt((StoreProductResponse item) -> soldByFamily.get(item.getId()))
                        .reversed())
                .limit(limit)
                .collect(Collectors.toCollection(ArrayList::new));
        if (fillWithRest && ranked.size() < limit) {
            Set<Long> picked = ranked.stream()
                    .map(StoreProductResponse::getId)
                    .collect(Collectors.toSet());
            all.stream()
                    .filter(item -> !Objects.equals(item.getId(), excludeId))
                    .filter(item -> !picked.contains(item.getId()))
                    .limit(limit - ranked.size())
                    .forEach(ranked::add);
        }
        return ranked;
    }

    private Map<Long, Integer> soldCounts(Long tenantId, List<StoreProductResponse> all) {
        Map<Long, StoreProductResponse> byVariant = new HashMap<>();
        for (StoreProductResponse item : all) {
            for (StoreVariantResponse variant : item.getVariants()) {
                byVariant.put(variant.getId(), item);
            }
        }
        List<Object[]> rows = saleRepository.findTopSellingProducts(
                tenantId, LocalDateTime.now().minusYears(10), PageRequest.of(0, 200));
        Map<Long, Integer> soldByFamily = new HashMap<>();
        for (Object[] row : rows) {
            Long productId = (Long) row[0];
            StoreProductResponse family = productId == null ? null : byVariant.get(productId);
            if (family == null) {
                continue;
            }
            soldByFamily.merge(family.getId(), ((Number) row[2]).intValue(), Integer::sum);
        }
        return soldByFamily;
    }

    private List<StoreProductResponse> buildStoreProducts(Long tenantId) {
        List<Product> online = onlineProducts(tenantId);
        Map<Long, List<ProductImageResponse>> imagesByProduct = imagesFor(tenantId, online);
        return families(online).stream()
                .map(family -> toStoreProduct(family, imagesByProduct))
                .sorted(Comparator.comparing(StoreProductResponse::getName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private List<Product> onlineProducts(Long tenantId) {
        return productRepository.findAllByTenantIdAndActiveTrueAndOnlineTrue(tenantId);
    }

    private Map<Long, List<ProductImageResponse>> imagesFor(Long tenantId, List<Product> products) {
        if (products.isEmpty()) {
            return Map.of();
        }
        return productImageService.listForAll(
                tenantId, products.stream().map(Product::getId).toList());
    }

    private StoreProductResponse toStoreProduct(
            Family family, Map<Long, List<ProductImageResponse>> imagesByProduct) {
        List<Product> variants = family.products().stream()
                .sorted(priceThenLabel())
                .toList();

        Product representative = variants.stream()
                .filter(candidate -> !imagesOf(imagesByProduct, candidate.getId()).isEmpty())
                .findFirst()
                .orElse(variants.get(0));

        List<ProductImageResponse> familyImages = imagesOf(imagesByProduct, representative.getId());

        List<StoreVariantResponse> variantDtos = variants.stream()
                .map(variant -> {
                    List<ProductImageResponse> ownImages = imagesOf(imagesByProduct, variant.getId());
                    return StoreVariantResponse.builder()
                            .id(variant.getId())
                            .label(variantLabel(variant))
                            .price(variant.getPrice() == null ? BigDecimal.ZERO : variant.getPrice())
                            .quantity(variant.getQuantity() == null ? 0 : variant.getQuantity())
                            .inStock(variant.getQuantity() != null && variant.getQuantity() > 0)
                            .images(ownImages.isEmpty() ? familyImages : ownImages)
                            .build();
                })
                .toList();

        BigDecimal price = variants.stream()
                .map(Product::getPrice)
                .filter(Objects::nonNull)
                .filter(value -> value.compareTo(BigDecimal.ZERO) > 0)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);

        String groupName = variants.get(0).getGroupName();
        boolean grouped = groupName != null && !groupName.isBlank();

        return StoreProductResponse.builder()
                .id(representative.getId())
                .name(grouped ? groupName.trim() : representative.getName())
                .category(firstNonBlank(variants.stream().map(Product::getCategory).toList()))
                .description(firstNonBlank(variants.stream().map(Product::getDescription).toList()))
                .price(price)
                .inStock(variants.stream().anyMatch(variant ->
                        variant.getQuantity() != null && variant.getQuantity() > 0))
                .hasVariants(grouped)
                .variants(variantDtos)
                .images(familyImages)
                .build();
    }

    private static List<ProductImageResponse> imagesOf(
            Map<Long, List<ProductImageResponse>> imagesByProduct, Long productId) {
        return imagesByProduct.getOrDefault(productId, List.of());
    }

    private static Comparator<Product> priceThenLabel() {
        return Comparator
                .comparing((Product product) -> {
                    BigDecimal price = product.getPrice();
                    return price == null || price.compareTo(BigDecimal.ZERO) <= 0
                            ? new BigDecimal("999999999") : price;
                })
                .thenComparing(StoreService::variantLabel, String.CASE_INSENSITIVE_ORDER);
    }

    private static String variantLabel(Product product) {
        String label = product.getVariantAttributes();
        return label == null || label.isBlank() ? product.getName() : label.trim();
    }

    private static String familyKey(Product product) {
        String group = product.getGroupName();
        return group == null || group.isBlank()
                ? "p:" + product.getId()
                : "g:" + group.trim();
    }

    private static String familyKeyById(List<Product> products, Long productId) {
        return products.stream()
                .filter(product -> product.getId().equals(productId))
                .map(StoreService::familyKey)
                .findFirst()
                .orElse("");
    }

    private static List<Family> families(List<Product> products) {
        Map<String, List<Product>> grouped = new LinkedHashMap<>();
        for (Product product : products) {
            grouped.computeIfAbsent(familyKey(product), key -> new ArrayList<>()).add(product);
        }
        return grouped.entrySet().stream()
                .map(entry -> new Family(entry.getKey(), entry.getValue()))
                .toList();
    }

    /** Tenant id behind a public store link, for actions that only need the id. */
    public Long resolveTenantId(String slug) {
        return resolveTenant(slug).getId();
    }

    private Tenant resolveTenant(String slug) {
        String requested = slug == null ? "" : slug.trim();
        if (requested.isEmpty()) {
            throw new ResourceNotFoundException("Store", "name", slug);
        }
        Long tokenTenantId = storeTokenService.resolve(requested);
        if (tokenTenantId != null) {
            return tenantRepository.findById(tokenTenantId)
                    .filter(Tenant::isActive)
                    // The stored code is the unique handle; a signed token for a
                    // different tenant must never resolve here.
                    .filter(tenant -> tenant.getStoreCode() == null
                            || tenant.getStoreCode().equalsIgnoreCase(requested))
                    .orElseThrow(() -> new ResourceNotFoundException("Store", "name", slug));
        }
        // Links shared before store ids were encoded still resolve by name/subdomain.
        List<Tenant> matches = tenantRepository.findAll().stream()
                .filter(Tenant::isActive)
                .filter(tenant -> {
                    String tenantSlug = StoreSlug.forTenant(tenant);
                    if (tenantSlug != null && tenantSlug.equalsIgnoreCase(requested)) {
                        return true;
                    }
                    return tenant.getSubdomain() != null
                            && tenant.getSubdomain().equalsIgnoreCase(requested);
                })
                .toList();
        if (matches.size() != 1) {
            throw new ResourceNotFoundException("Store", "name", slug);
        }
        return matches.get(0);
    }

    private String ownerAvatarUrl(Long tenantId) {
        return userRepository.findOwnerWithAvatar(tenantId)
                .map(owner -> avatarStorageService.publicUrl(
                        tenantId, owner.getId(), owner.getAvatarPath()))
                .orElse(null);
    }

    private static String businessName(Tenant tenant, TenantSettings settings) {
        if (settings != null && settings.getBusinessName() != null
                && !settings.getBusinessName().isBlank()) {
            return settings.getBusinessName().trim();
        }
        return tenant.getName();
    }

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first.trim() : blankToNull(second);
    }

    private static String firstNonBlank(List<String> values) {
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .findFirst()
                .orElse(null);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record Family(String key, List<Product> products) {
    }
}
