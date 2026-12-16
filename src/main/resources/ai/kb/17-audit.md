id: audit-log
module: audit
permission: audit:view
screens: audit, /app/audit, audit log
title: Audit Log: tracking changes
keywords: audit, audit log, history, changes, before, after, who changed, device, summary, filter, area, action, create, update, delete, login
---
The **Audit Log** records "Every change on the system, with before and after values." You need the `audit:view` permission.

## Use the log
1. Filter by **Area** (Product, Expense, Business settings, Subscription package, Tenant, Subscription, Payment request, Staff, Platform settings, Sign-in, and more), **Action** (CREATE, UPDATE, DELETE, ACTIVATE, DEACTIVATE, RESTOCK, APPROVE, REJECT, LOGIN, LOGIN_FAILED), and **From** / **To** dates.
2. Use **Clear filters** to remove the filters.
3. The table shows **When**, **Who**, **Action**, **Area**, **Device** and **Summary**. Expand a row to see the **Before** and **After** values. Device and location show where the change was made.
4. The log is shown 10 entries per page.

## Troubleshooting
- "No audit entries" - nothing matches the current filters; clear them or widen the dates.
- "Failed to load the audit log" - check your connection and retry.
- Names of products, settings and other items are shown in the Summary so changes are easy to identify.
