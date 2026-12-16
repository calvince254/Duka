id: inventory
module: inventory
permission: inventory:view
screens: inventory, /app/inventory
title: Inventory: viewing stock, prices and stock batches
keywords: inventory, stock, stock levels, low stock, out of stock, view stock, stock batches, batch, restock, qr labels, price, reset, download
---
The **Inventory** page says: "Stock for products you have restocked. Sales draw stock down automatically." A product appears here only after it has been restocked.

## Columns and filters
- Columns: **Name**, **Category**, **Price (KES)**, **Stock**, **Status**, **QR Labels**, **Actions**. Currency follows your business currency in Settings.
- Status shows **In stock**, **Low** (stock is low, below the low-stock threshold, default 10) or **Out**.
- Filters: **All**, **Low stock**, **Out of stock**. Search by name, SKU or category.
- Tags show **Wholesale**, the number of variants, and QR label progress (labeled/stock).

## Actions on a stocked item
- **Restock** opens the restock form (needs the `inventory:edit` permission).
- **View Stock** opens **Stock — {title}** showing **On hand** and each batch (**Batch 1**, **Batch 2**, ...) with "Received q · Buying c · Selling s" and the supplier/receipt details. The oldest batch sells first. **Download** downloads the saved receipt.
- **Reset** resets QR label counts for that item.
- **QR labels** / **Download** adds or downloads QR labels (see the QR codes guide).

## Restocking
Use **Restock Item** (top button) to restock items in bulk, or **Restock** on a row to restock one product. Enter the quantity received, buying price and selling price. Restock adds a new batch; sales draw stock from the oldest batch first.

## Empty states
- "No restocked items yet. Use Restock Item to add stock to a product from Products." - open Products, add the product, then come back and restock it.
- "No stocked items match ..." - clear the search or filter.
