id: business-settings
module: settings
permission: settings:view
screens: settings, /app/settings, business settings
title: Business settings
keywords: settings, business settings, currency, low stock threshold, sync mode, single seller, multi-seller, shop types, business name, phone, shop locations, location, kra pin, tax id, tax rate, receipt header, receipt footer, save settings
---
**Settings** has the subtitle "Business profile, receipts and staff access." The **Business** tab holds your shop profile. Saving needs the `settings:edit` permission; tabs **Roles** and **Team** appear only with `roles:view` / `users:view`.

## General
- **Currency**: choose KES, USD, EUR, GBP, TZS or UGX.
- **Low stock threshold (units)**: stock below this is flagged Low in Inventory and alerts.
- **Sync mode**: **Single Seller (Periodic Sync)** allows one person to sell at a time; **Multi-Seller (Real-time Validation)** and **Multi-Seller (Optimistic)** let several staff sell at once.
- **Shop types**: pick 1 to 5 (hint "Pick 1 to 5 (x of 5 selected)."). Customers filter shops by these in Find a Product or Shop. Validation: "Pick at least one shop type."

## Business information
- **Business name**, **Phone**, **Tax ID (KRA PIN)**, **Tax rate (%)** (0-100).
- **Shop locations**: enter **Shop name**, **Phone** and **Address or landmark**. Use **+ Add another location** (up to 10) or **Remove**. At least one location is required before selling: "Add your shop location before you start selling." Locations are shown on your online store.

## Receipt
- **Header** is editable; the receipt preview updates as you type. **Footer** is read-only and "Managed by Calpex support and shown on every receipt for all staff."

## Save and troubleshoot
- Tap **Save Settings**. Success shows "Settings saved successfully". Hint: "Business name, contacts and receipt text apply to new receipts."
- "Failed to save settings" or "Failed to load settings" - check your connection and retry.
- "Shop types are unavailable right now. Save other settings and retry later." - save the rest and retry shop types shortly.
- If **Save Settings** is unavailable, your role lacks `settings:edit` - ask the shop owner.
