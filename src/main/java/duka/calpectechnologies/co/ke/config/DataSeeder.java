package duka.calpectechnologies.co.ke.config;

import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Permission;
import duka.calpectechnologies.co.ke.entity.PermissionScope;
import duka.calpectechnologies.co.ke.entity.PlatformAdmin;
import duka.calpectechnologies.co.ke.entity.PlatformAdminRole;
import duka.calpectechnologies.co.ke.entity.PlatformRole;
import duka.calpectechnologies.co.ke.entity.Role;
import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.entity.UserRole;
import duka.calpectechnologies.co.ke.repository.PermissionRepository;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRepository;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRoleRepository;
import duka.calpectechnologies.co.ke.repository.PlatformRoleRepository;
import duka.calpectechnologies.co.ke.repository.RoleRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionPackageRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final PermissionRepository permissionRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final PlatformRoleRepository platformRoleRepository;
    private final PlatformAdminRoleRepository platformAdminRoleRepository;
    private final RoleRepository roleRepository;
    private final SubscriptionPackageRepository subscriptionPackageRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${duka.platform-admin.name:Platform Admin}")
    private String platformAdminName;

    @Value("${duka.platform-admin.email:admin@calpexduka.com}")
    private String platformAdminEmail;

    @Value("${duka.platform-admin.password:admin123}")
    private String platformAdminPassword;

    @Override
    public void run(String... args) {
        seedPermissions();
        seedSubscriptionPackages();
        seedPlatformAdmin();
        ensurePlatformSuperRole();
    }

    private void seedPermissions() {
        List<Permission> defaults = Arrays.asList(
            // Inventory permissions
            Permission.builder().key("inventory:view").module("inventory").description("View products and stock").displayOrder(1).build(),
            Permission.builder().key("inventory:create").module("inventory").description("Add new products").displayOrder(2).build(),
            Permission.builder().key("inventory:edit").module("inventory").description("Edit products and stock").displayOrder(3).build(),
            Permission.builder().key("inventory:delete").module("inventory").description("Delete products").displayOrder(4).build(),
            
            // QR Code permissions
            Permission.builder().key("qrcode:generate").module("qrcode").description("Generate QR codes").displayOrder(1).build(),
            Permission.builder().key("qrcode:print").module("qrcode").description("Print QR code sheets").displayOrder(2).build(),
            
            // Sales permissions
            Permission.builder().key("sales:view").module("sales").description("View sales history").displayOrder(1).build(),
            Permission.builder().key("sales:create").module("sales").description("Process sales").displayOrder(2).build(),
            Permission.builder().key("sales:refund").module("sales").description("Process refunds").displayOrder(3).build(),
            
            // Orders permissions
            Permission.builder().key("orders:view").module("orders").description("View purchase orders").displayOrder(1).build(),
            Permission.builder().key("orders:create").module("orders").description("Create purchase orders").displayOrder(2).build(),
            Permission.builder().key("orders:edit").module("orders").description("Edit purchase orders").displayOrder(3).build(),
            Permission.builder().key("orders:receive").module("orders").description("Mark orders as received").displayOrder(4).build(),
            
            // Expenses permissions
            Permission.builder().key("expenses:view").module("expenses").description("View expenses").displayOrder(1).build(),
            Permission.builder().key("expenses:create").module("expenses").description("Record expenses").displayOrder(2).build(),
            Permission.builder().key("expenses:edit").module("expenses").description("Edit expenses").displayOrder(3).build(),
            Permission.builder().key("expenses:delete").module("expenses").description("Delete expenses").displayOrder(4).build(),
            
            // Calendar permissions
            Permission.builder().key("calendar:view").module("calendar").description("View calendar events").displayOrder(1).build(),
            Permission.builder().key("calendar:edit").module("calendar").description("Manage calendar events").displayOrder(2).build(),
            
            // Monitoring permissions
            Permission.builder().key("monitoring:view").module("monitoring").description("View dashboard and alerts").displayOrder(1).build(),
            
            // Settings permissions
            Permission.builder().key("settings:view").module("settings").description("View settings").displayOrder(1).build(),
            Permission.builder().key("settings:edit").module("settings").description("Edit settings").displayOrder(2).build(),
            
            // User management permissions
            Permission.builder().key("users:view").module("users").description("View staff members").displayOrder(1).build(),
            Permission.builder().key("users:create").module("users").description("Add staff members").displayOrder(2).build(),
            Permission.builder().key("users:edit").module("users").description("Edit staff members").displayOrder(3).build(),
            Permission.builder().key("users:deactivate").module("users").description("Deactivate staff").displayOrder(4).build(),
            
            // Role management permissions
            Permission.builder().key("roles:view").module("roles").description("View roles").displayOrder(1).build(),
            Permission.builder().key("roles:create").module("roles").description("Create roles").displayOrder(2).build(),
            Permission.builder().key("roles:edit").module("roles").description("Edit roles").displayOrder(3).build(),
            Permission.builder().key("roles:delete").module("roles").description("Delete roles").displayOrder(4).build(),
            
            // Reports permissions
            Permission.builder().key("reports:view").module("reports").description("View reports").displayOrder(1).build(),

            // Messaging permissions
            Permission.builder().key("messaging:view").module("messaging").description("View storefront inquiries").displayOrder(1).build(),

            // Audit permissions
            Permission.builder().key("audit:view").module("audit").description("View the audit log").displayOrder(1).build(),

            // Platform administration permissions (platform console only)
            Permission.builder().key("platform:dashboard:view").module("dashboard").scope(PermissionScope.PLATFORM).description("View the platform dashboard").displayOrder(1).build(),
            Permission.builder().key("platform:tenants:view").module("tenants").scope(PermissionScope.PLATFORM).description("View and search businesses").displayOrder(1).build(),
            Permission.builder().key("platform:tenants:create").module("tenants").scope(PermissionScope.PLATFORM).description("Register new businesses").displayOrder(2).build(),
            Permission.builder().key("platform:tenants:edit").module("tenants").scope(PermissionScope.PLATFORM).description("Activate, suspend or edit businesses").displayOrder(3).build(),
            Permission.builder().key("platform:tenants:delete").module("tenants").scope(PermissionScope.PLATFORM).description("Delete businesses").displayOrder(4).build(),
            Permission.builder().key("platform:subscriptions:view").module("subscriptions").scope(PermissionScope.PLATFORM).description("View subscriptions").displayOrder(1).build(),
            Permission.builder().key("platform:subscriptions:manage").module("subscriptions").scope(PermissionScope.PLATFORM).description("Create and change subscriptions").displayOrder(2).build(),
            Permission.builder().key("platform:packages:view").module("packages").scope(PermissionScope.PLATFORM).description("View subscription packages").displayOrder(1).build(),
            Permission.builder().key("platform:packages:manage").module("packages").scope(PermissionScope.PLATFORM).description("Create and edit subscription packages").displayOrder(2).build(),
            Permission.builder().key("platform:licenses:view").module("licenses").scope(PermissionScope.PLATFORM).description("View tenant licenses").displayOrder(1).build(),
            Permission.builder().key("platform:licenses:manage").module("licenses").scope(PermissionScope.PLATFORM).description("Assign licenses to businesses").displayOrder(2).build(),
            Permission.builder().key("platform:payments:view").module("payments").scope(PermissionScope.PLATFORM).description("View payment requests").displayOrder(1).build(),
            Permission.builder().key("platform:payments:review").module("payments").scope(PermissionScope.PLATFORM).description("Approve or reject payments").displayOrder(2).build(),
            Permission.builder().key("platform:analytics:view").module("analytics").scope(PermissionScope.PLATFORM).description("View platform analytics").displayOrder(1).build(),
            Permission.builder().key("platform:audit:view").module("audit").scope(PermissionScope.PLATFORM).description("View the platform audit log").displayOrder(1).build(),
            Permission.builder().key("platform:settings:view").module("settings").scope(PermissionScope.PLATFORM).description("View platform settings").displayOrder(1).build(),
            Permission.builder().key("platform:settings:edit").module("settings").scope(PermissionScope.PLATFORM).description("Edit platform settings").displayOrder(2).build(),
            Permission.builder().key("platform:roles:view").module("roles").scope(PermissionScope.PLATFORM).description("View platform roles").displayOrder(1).build(),
            Permission.builder().key("platform:roles:create").module("roles").scope(PermissionScope.PLATFORM).description("Create platform roles").displayOrder(2).build(),
            Permission.builder().key("platform:roles:edit").module("roles").scope(PermissionScope.PLATFORM).description("Edit platform roles").displayOrder(3).build(),
            Permission.builder().key("platform:roles:delete").module("roles").scope(PermissionScope.PLATFORM).description("Delete platform roles").displayOrder(4).build(),
            Permission.builder().key("platform:admins:view").module("admins").scope(PermissionScope.PLATFORM).description("View platform admins").displayOrder(1).build(),
            Permission.builder().key("platform:admins:create").module("admins").scope(PermissionScope.PLATFORM).description("Add platform admins").displayOrder(2).build(),
            Permission.builder().key("platform:admins:edit").module("admins").scope(PermissionScope.PLATFORM).description("Change platform admin roles").displayOrder(3).build(),

            // AI configuration permissions (platform console only)
            Permission.builder().key("platform:ai:view").module("ai").scope(PermissionScope.PLATFORM).description("View AI model configurations").displayOrder(1).build(),
            Permission.builder().key("platform:ai:manage").module("ai").scope(PermissionScope.PLATFORM).description("Add, edit, test and activate AI models").displayOrder(2).build()
        );

        // Add permissions introduced after the first install without touching existing rows.
        var existingKeys = permissionRepository.findAll().stream()
                .map(Permission::getKey)
                .collect(java.util.stream.Collectors.toSet());
        List<Permission> missing = defaults.stream()
                .filter(permission -> !existingKeys.contains(permission.getKey()))
                .toList();
        if (!missing.isEmpty()) {
            permissionRepository.saveAll(missing);
            log.info("Seeded {} new permissions", missing.size());
        } else {
            log.info("All {} permissions already present", defaults.size());
        }

        grantAllPermissionsToOwners();
        ensureSellerRoles();
    }

    /**
     * The seeded platform admin (and any admin created before platform roles
     * existed) keeps full platform access through a system SUPER_ADMIN role.
     * New admins get whatever roles the creator assigns.
     */
    private void ensurePlatformSuperRole() {
        List<Permission> platformPermissions = permissionRepository.findByScope(PermissionScope.PLATFORM);

        PlatformRole superRole = platformRoleRepository.findByName("SUPER_ADMIN")
                .orElseGet(() -> platformRoleRepository.save(PlatformRole.builder()
                        .name("SUPER_ADMIN")
                        .description("Full platform administration access")
                        .isSystemRole(true)
                        .permissions(new HashSet<>())
                        .build()));

        boolean changed = false;
        for (Permission permission : platformPermissions) {
            if (superRole.getPermissions().add(permission)) {
                changed = true;
            }
        }
        if (changed) {
            platformRoleRepository.save(superRole);
        }

        int assigned = 0;
        for (PlatformAdmin admin : platformAdminRepository.findAll()) {
            if (platformAdminRoleRepository.findAllByPlatformAdminId(admin.getId()).isEmpty()) {
                platformAdminRoleRepository.save(PlatformAdminRole.builder()
                        .platformAdminId(admin.getId())
                        .platformRoleId(superRole.getId())
                        .build());
                assigned++;
            }
        }
        if (assigned > 0) {
            log.info("Assigned {} platform admin(s) to SUPER_ADMIN", assigned);
        }
    }

    /**
     * OWNER roles are system roles with full business access. Make sure tenants
     * created before a new permission existed also receive it, and never grant
     * platform-scope permissions through a business role.
     */
    private void grantAllPermissionsToOwners() {
        List<Permission> tenantPermissions = permissionRepository.findByScope(PermissionScope.TENANT);
        int updated = 0;
        for (Role owner : roleRepository.findAllByName("OWNER")) {
            boolean changed = false;
            for (Permission permission : tenantPermissions) {
                if (owner.getPermissions().add(permission)) {
                    changed = true;
                }
            }
            if (changed) {
                roleRepository.save(owner);
                updated++;
            }
        }
        if (updated > 0) {
            log.info("Granted new permissions to {} OWNER role(s)", updated);
        }
    }

    /**
     * Every tenant ships with a SELLER system role so owners can add staff
     * immediately and then customise access by creating their own roles.
     */
    private void ensureSellerRoles() {
        Set<String> sellerKeys = Set.of("sales:view", "sales:create", "inventory:view");
        Set<Permission> sellerPermissions =
                new HashSet<>(permissionRepository.findByKeyIn(sellerKeys));
        int created = 0;
        int assigned = 0;
        for (Tenant tenant : tenantRepository.findAll()) {
            var existing = roleRepository.findByNameAndTenantId("SELLER", tenant.getId());
            Role sellerRole;
            if (existing.isPresent()) {
                sellerRole = existing.get();
            } else {
                sellerRole = roleRepository.save(Role.builder()
                        .tenantId(tenant.getId())
                        .name("SELLER")
                        .description("Counter staff: sell, view sales and products")
                        .isSystemRole(true)
                        .permissions(new HashSet<>(sellerPermissions))
                        .build());
                created++;
            }
            // Backfill: active staff created before roles existed get the default SELLER role.
            for (User user : userRepository.findAllByTenantId(tenant.getId())) {
                if (!Boolean.TRUE.equals(user.getActive())) {
                    continue;
                }
                if (userRoleRepository.findAllByUserId(user.getId()).isEmpty()) {
                    userRoleRepository.save(UserRole.builder()
                            .userId(user.getId())
                            .roleId(sellerRole.getId())
                            .build());
                    assigned++;
                }
            }
        }
        if (created > 0) {
            log.info("Created {} default SELLER role(s)", created);
        }
        if (assigned > 0) {
            log.info("Assigned {} role-less user(s) to their tenant's SELLER role", assigned);
        }
    }

    /**
     * Default package catalog. Only seeded when the table is empty so the
     * platform admin's later edits are never overwritten.
     */
    private void seedSubscriptionPackages() {
        if (subscriptionPackageRepository.count() > 0) {
            log.info("Subscription packages already present, skipping seed");
            return;
        }
        List<SubscriptionPackage> packages = Arrays.asList(
            SubscriptionPackage.builder()
                .code("TRIAL").name("Free trial").billingType(BillingType.TRIAL)
                .durationDays(14).graceDays(3).sortOrder(0)
                .description("Full access for a limited number of days")
                .build(),
            SubscriptionPackage.builder()
                .code("PAYG").name("Pay as you use").billingType(BillingType.COMMISSION)
                .commissionPercent(new BigDecimal("1.00")).graceDays(5).sortOrder(1)
                .description("A percentage of every sale, billed monthly")
                .build(),
            SubscriptionPackage.builder()
                .code("MONTHLY").name("Monthly").billingType(BillingType.FIXED)
                .price(new BigDecimal("1500.00")).durationMonths(1).graceDays(3).sortOrder(2)
                .description("One month of access")
                .build(),
            SubscriptionPackage.builder()
                .code("QUARTERLY").name("3 months").billingType(BillingType.FIXED)
                .price(new BigDecimal("4000.00")).durationMonths(3).graceDays(3).sortOrder(3)
                .description("Three months of access")
                .build(),
            SubscriptionPackage.builder()
                .code("HALF_YEARLY").name("6 months").billingType(BillingType.FIXED)
                .price(new BigDecimal("7500.00")).durationMonths(6).graceDays(3).sortOrder(4)
                .description("Six months of access")
                .build(),
            SubscriptionPackage.builder()
                .code("YEARLY").name("Yearly").billingType(BillingType.FIXED)
                .price(new BigDecimal("14000.00")).durationMonths(12).graceDays(3).sortOrder(5)
                .description("One year of access")
                .build()
        );
        subscriptionPackageRepository.saveAll(packages);
        log.info("Seeded {} subscription packages", packages.size());
    }

    private void seedPlatformAdmin() {
        if (platformAdminRepository.existsByEmail(platformAdminEmail)) {
            log.info("Platform super user {} already exists, skipping...", platformAdminEmail);
            return;
        }

        // Create the platform super user who manages tenants
        PlatformAdmin admin = PlatformAdmin.builder()
                .name(platformAdminName)
                .email(platformAdminEmail)
                .passwordHash(passwordEncoder.encode(platformAdminPassword))
                .build();

        platformAdminRepository.save(admin);
        log.info("Seeded platform super user: {}", platformAdminEmail);
        if ("admin123".equals(platformAdminPassword)) {
            log.warn("Platform super user is using the default password. Change it after first login.");
        }
    }
}
