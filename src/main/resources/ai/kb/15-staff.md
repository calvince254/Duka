id: staff-users
module: users
permission: users:view
screens: settings, /app/settings, team, staff users
title: Staff accounts and selling access
keywords: staff, staff users, team, add user, add staff, user, users, roles, can sell, allowed to sell, not allowed, deactivate, activate, single seller, temporary password, deactivate staff member
---
Open **Settings** and choose the **Team** tab (**Staff users**). You need the `users:view` permission.

## Add a staff member
Needs the `users:create` permission.
1. Tap **+ Add User**.
2. Enter **Name** ("Enter the staff member's name.") and **Email** ("Enter the staff member's email." / "Enter a valid email address.").
3. Under **Assign Roles** tick the roles to give them (if none exist, create one first in the **Roles** tab).
4. Optionally tick **Allowed to sell (can use the POS and reserve stock)**.
5. Save. A temporary password is generated and the login details are emailed to the staff member: "User created. Login details were emailed to {email}." They must change the password on first sign-in.

## Editing roles and selling access
- The **Roles** row action lets you change which roles a staff member has.
- The **Can sell** column shows **Allowed** or **Not allowed**; use the action to allow or block a user from selling. Selling also requires the matching role permissions (for example Sales access to open New Sale).
- In **Single Seller** sync mode only one person can sell at a time: "Single Seller sync allows one seller at a time. Switch sync mode for more." To allow more sellers, the owner changes the sync mode in **Settings** -> **Business** to a multi-seller mode.

## Deactivate or reactivate
The owner row is **Locked** and cannot be changed. For other staff use **Deactivate** / **Activate** (needs `users:deactivate`). Deactivating asks for confirmation and blocks sign-in: they can no longer sign in until reactivated.

## Troubleshooting
- "Failed to load staff users", "Failed to create user", "Failed to update roles", "Failed to update selling access" or "Failed to deactivate/activate user" - check your connection and retry.
- Staff member did not get the email: check the email address, then reset the password or ask them to use **Forgot password**.
- "No roles yet. Create a role first." - open the **Roles** tab and add a role.
