id: roles-permissions
module: roles
permission: roles:view
screens: settings, /app/settings, roles
title: Roles and permissions
keywords: role, roles, permissions, permission, add role, edit role, delete role, system role, seller role, owner role, access, can view, who can see, no access
---
Open **Settings** and choose the **Roles** tab ("Roles & permissions — Who can sell, manage stock and view reports."). You need the `roles:view` permission.

## What roles do
A role is a set of permission keys grouped by area: Inventory, QR codes, Sales, Orders, Expenses, Calendar, Monitoring, Settings, Users, Roles, Reports and Audit log. Staff members get permissions from their assigned roles. Menu items and buttons appear only when the matching permission is present; opening a page without permission shows **No access**.

## Add or edit a role
1. Tap **+ Add Role** (needs `roles:create`) or **Edit** / **Edit permissions** on an existing role.
2. Enter **Role Name** (validation "Enter a role name." and "Role name must be at least 2 characters.") and optionally **Description**.
3. Tick the permissions in each group (at least one: "Select at least one permission.") and save.
4. Permissions apply immediately on the server; staff see the new menu the next time they open the app.

## Built-in roles and limits
- The **OWNER** role is locked and always has all shop permissions.
- The **SELLER** role is built-in and shown with a **System** badge; its name is fixed but you can edit its permissions ("This is the built-in seller role, so its name is fixed. Choose what sellers can see below.").
- Only non-system roles can be deleted (needs `roles:delete`). Confirming **Delete this role?** removes the permissions it granted to its staff.

## Troubleshooting
- A staff member cannot see a page: edit their role and tick that area's view permission, or assign a different role in **Team** -> **Roles**.
- "Your role does not include this page. Ask an administrator to update your permissions if you need it." appears on the **No access** page - ask the shop owner to update your role.
