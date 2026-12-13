package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.SelfRegisterRequest;
import duka.calpectechnologies.co.ke.dto.TenantRegistrationRequest;
import duka.calpectechnologies.co.ke.dto.TenantRegistrationResponse;
import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Role;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.entity.UserRole;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionPackageRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.repository.UserRoleRepository;
import duka.calpectechnologies.co.ke.util.PasswordGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantService {

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPackageRepository subscriptionPackageRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final PlatformSettingsService platformSettingsService;
    private final RoleService roleService;
    private final AuditLogService auditLogService;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final StoreTokenService storeTokenService;

    @Value("${app.frontend.base-url:http://localhost:4200}")
    private String frontendBaseUrl;

    /**
     * Registers a new tenant with owner user in a single transaction.
     */
    @Transactional
    public TenantRegistrationResponse registerTenant(TenantRegistrationRequest request) {
        String tempPassword = PasswordGenerator.generateSecurePassword();
        return createTenant(request.getName(), request.getOwnerName(), request.getOwnerEmail(),
                tempPassword, true);
    }

    /**
     * Public owner sign-up. The owner chooses their own password, so no forced change.
     */
    @Transactional
    public TenantRegistrationResponse selfRegister(SelfRegisterRequest request) {
        if (!platformSettingsService.getSettings().isAllowSelfRegistration()) {
            throw new BadRequestException(
                    "Self registration is disabled. Contact the platform to get an account.");
        }
        return createTenant(request.businessName(), request.ownerName(), request.email(),
                request.password(), false);
    }

    private TenantRegistrationResponse createTenant(String businessName, String ownerName,
                                                    String ownerEmail, String rawPassword,
                                                    boolean requirePasswordChange) {
        String name = businessName.trim();
        String email = ownerEmail.trim().toLowerCase(Locale.ROOT);

        // Check if tenant name already exists
        if (tenantRepository.existsByName(name)) {
            throw new BadRequestException("Tenant name already exists");
        }
        if (userRepository.existsByEmail(email) || platformAdminRepository.existsByEmail(email)) {
            throw new BadRequestException("An account with this email already exists");
        }

        // Create the tenant
        Tenant tenant = Tenant.builder()
                .name(name)
                .contactEmail(email)
                .build();

        Tenant savedTenant = tenantRepository.save(tenant);
        // The store code is derived from the generated tenant id, so it can only
        // be stamped once the row exists. The unique column guarantees no two
        // shops ever share a storefront link.
        savedTenant.setStoreCode(storeTokenService.create(savedTenant.getId()));
        savedTenant = tenantRepository.save(savedTenant);
        log.info("Tenant created: {} (ID: {})", savedTenant.getName(), savedTenant.getId());

        // Create default subscription using the platform-configured trial package (fallback 14 days)
        SubscriptionPackage trialPackage = subscriptionPackageRepository
                .findFirstByCodeAndActiveTrue("TRIAL")
                .orElse(null);
        int trialDays = trialPackage != null && trialPackage.getDurationDays() != null
                && trialPackage.getDurationDays() > 0
                ? trialPackage.getDurationDays()
                : 14;
        Subscription subscription = Subscription.builder()
                .tenant(savedTenant)
                .planType(Subscription.PlanType.TRIAL)
                .status(Subscription.SubscriptionStatus.TRIAL)
                .startDate(java.time.LocalDateTime.now())
                .endDate(java.time.LocalDateTime.now().plusDays(trialDays))
                .maxUsers(3)
                .maxProducts(100)
                .packageId(trialPackage != null ? trialPackage.getId() : null)
                .billingType(BillingType.TRIAL)
                .build();
        subscriptionRepository.save(subscription);
        log.info("Trial subscription created for tenant {}", savedTenant.getId());

        // Create default tenant settings
        TenantSettings settings = TenantSettings.builder()
                .tenantId(savedTenant.getId())
                .businessName(name)
                .currency("KES")
                .taxRate(new java.math.BigDecimal("0.16")) // 16% VAT in Kenya, stored as fraction
                .lowStockThreshold(10)
                .syncMode(TenantSettings.SyncMode.SINGLE_SELLER)
                .receiptHeader("Thank you for shopping with us!")
                .receiptFooter("Powered by Calpex Duka")
                .build();
        tenantSettingsRepository.save(settings);
        log.info("Default settings created for tenant {}", savedTenant.getId());

        // Create the owner user. Self sign-ups must verify their email before login;
        // platform-created tenants are pre-verified, receive a generated temporary
        // password by email, and must change it on first login.
        String verificationToken = requirePasswordChange ? null : UUID.randomUUID().toString().replace("-", "");
        User owner = User.builder()
                .tenantId(savedTenant.getId())
                .name(ownerName.trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .mustChangePassword(requirePasswordChange)
                .active(true)
                .canSell(true)
                .emailVerified(requirePasswordChange)
                .verificationToken(verificationToken)
                .build();

        User savedOwner = userRepository.save(owner);
        log.info("Owner user created: {} ({}) for tenant {}",
                savedOwner.getName(), savedOwner.getEmail(), savedTenant.getId());

        // Create OWNER role for this tenant and assign to owner
        Role ownerRole = roleService.createOwnerRole(savedTenant.getId());
        UserRole userRole = UserRole.builder()
                .userId(savedOwner.getId())
                .roleId(ownerRole.getId())
                .build();
        userRoleRepository.save(userRole);
        log.info("OWNER role assigned to user {}", savedOwner.getId());

        // Ready-to-use role for counter staff.
        roleService.createSellerRole(savedTenant.getId());

        auditLogService.recordPlatformAction("tenant", savedTenant.getId(), "CREATE",
                "Registered " + savedTenant.getName() + " (" + email + ")", null,
                Map.of("tenantId", savedTenant.getId(), "name", savedTenant.getName(),
                        "owner", email));

        if (verificationToken != null) {
            emailService.sendVerificationEmail(email, ownerName.trim(), name,
                    frontendBaseUrl + "/verify-email?token=" + verificationToken);
        }

        boolean ownerEmailSent = false;
        if (requirePasswordChange) {
            ownerEmailSent = emailService.sendTenantOwnerWelcomeEmail(
                    email, ownerName.trim(), rawPassword, name);
        }

        String message;
        if (requirePasswordChange) {
            message = ownerEmailSent
                    ? "Tenant created successfully. Login details were emailed to " + email + "."
                    : "Tenant created, but the welcome email could not be sent. Check the mail settings and reset the owner's password.";
        } else {
            message = "Account created. We emailed you an activation link - click it to verify your email, then sign in.";
        }

        return TenantRegistrationResponse.builder()
                .tenantId(savedTenant.getId())
                .message(message)
                .build();
    }

    /**
     * Get tenant by ID
     */
    @Transactional(readOnly = true)
    public Tenant getTenantById(Long tenantId) {
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new BadRequestException("Tenant not found"));
    }
}
