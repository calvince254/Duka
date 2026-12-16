id: subscription-packages
module: subscription
permission: settings:view|inventory:view|sales:view|sales:create|orders:view|expenses:view|calendar:view|reports:view|messaging:view|audit:view|users:view|roles:view
screens: packages, /app/packages
title: Packages, license and billing
keywords: package, packages, license, expired, locked, grace period, subscription, billing, pay as you use, commission, fixed term, trial, renew, choose package, settle balance, payment request, mpesa, unlock
---
**Packages** ("Your license and available packages") shows your shop's current subscription and available plans. When your license is locked you are taken here automatically and other pages are disabled.

## Current license
The **Current license** card shows the package name (or "No package selected"), its status (**Trial**, **Active**, **Past due**, **Suspended**, **Cancelled**, **Expired**), the billing type, **Cycle ends** / **Expires** and **Days left**.

Billing types:
- **Pay as you use**: a percentage of every sale, billed at the end of each month. **Charged so far** shows what has accrued; when the month ends a bill appears and you have a grace period to pay before locking.
- **Fixed term**: a fixed license price for a set period.
- **Trial**: free trial.

## Choose, renew or settle
- In **Available packages** tap **Choose {name}** or **Renew {name}** (needs the `settings:edit` permission). The current package is tagged **Current**; buttons are disabled while a request is awaiting confirmation.
- **Pay as you use**: the dialog **Switch to pay as you use** switches instantly with no upfront payment and no approval needed; any remaining days on the old package are replaced. Confirm with **Switch now**.
- **Fixed term**: the dialog **Confirm package** shows the price. Pay via M-Pesa to Calpex Technologies, optionally enter **Payment note (optional)** (for example the M-Pesa reference) and tap **Send request**. The request appears under **Payment awaiting confirmation**; the platform confirms the payment and activates your package.
- If you owe a pay-as-you-use balance, tap **Settle {amount}** on the balance card and send the settlement request. You can change packages once the platform confirms it.

## Status messages
- **License expired** banner: "Your account is locked. Choose a package below and pay; the platform will unlock it after confirming."
- **Grace period** banner: pay by the grace end date to avoid locking your account.
- "Clear your pay-as-you-use balance of {amount} before changing packages." - settle the balance first.
- "Could not load your packages. Please refresh and try again.", "Could not send the request. Please try again.", "Could not settle the balance. Please try again." - check your connection and retry.
