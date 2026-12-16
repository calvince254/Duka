id: purchase-orders
module: orders
permission: orders:view
screens: orders, /app/orders, purchase orders
title: Purchase orders: creating, receiving and cancelling
keywords: order, orders, purchase order, purchase orders, supplier, supplier phone, expected delivery, line items, receive order, receive stock, cancel order, new order, reference
---
**Purchase Orders** holds "Restock orders from suppliers. Receive stock straight into Inventory."

## Create a purchase order
Needs the `orders:create` permission.
1. Tap **+ New Order** and fill **Supplier Name** (error "Enter the supplier name.") and **Supplier Phone** (error "Enter a valid phone number (at least 7 digits).").
2. Optionally choose an **Expected Delivery Date**.
3. Under **Line Items**, pick the product family in **Select product**, then the exact variant in **Select variant**, and enter quantity, buying price and selling price. Buying and selling prices carry into the stock batch when the order is received.
4. Tap **+ Add Item** to add more lines, add **Notes** if needed, then tap **Create Order**.
Validation hints: "Add at least one line item." and "Complete the highlighted lines: each needs a variant, quantity, buying price and selling price."

## Receive a purchase order
Needs the `orders:receive` permission.
1. On a **Pending** order tap **Receive**.
2. In **Receive Order - {ref}**, enter the **Receive Qty** for each line (zero means the line was not delivered).
3. Tap **Receive Order**. Each delivered line becomes a stock batch in **Inventory** at its buying and selling prices, linked to the supplier.
If the order has no supplier phone, the app blocks receiving: "This order has no supplier phone. Orders must record the supplier phone before stock can be received." Create the order with a valid supplier phone instead.

## Cancel an order
Needs the `orders:edit` permission. On a **Pending** order tap **Cancel**, then **Cancel Order** in the confirmation. The order is marked CANCELLED and no stock or prices change.

## Troubleshooting
- Search is by supplier name; filters are **All statuses**, **Pending**, **Received**, **Cancelled**.
- "Failed to load orders", "Failed to create order", "Failed to receive order" or "Failed to cancel order" - check your connection and retry.
- If **Receive**, **Cancel** or **+ New Order** is missing, your role lacks that permission - ask the shop owner.
