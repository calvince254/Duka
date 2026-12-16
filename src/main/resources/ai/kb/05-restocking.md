id: restocking
module: inventory
permission: inventory:edit
screens: inventory, /app/inventory, restock
title: Restocking stock and setting prices
keywords: restock, restocking, restock item, received quantity, buying price, selling price, bulk, bought in bulk, conversion, wholesale, wholesale price, min items for wholesale, batch, receipt, stock batch, reprice
---
Restocking adds stock and sets the buying and selling price for a product in **Inventory**. You need the `inventory:edit` permission.

## Restock one product
1. In **Inventory**, tap **Restock** on the product row, or **Restock Item** at the top.
2. Under **Restock {name}** check **Current stock**, then enter **Received quantity ({unit})**.
3. If you bought in bulk, tick **Bought in bulk (enter bulk quantity, conversion and total paid)** and fill **Bulk quantity**, **1 bulk unit =** and **Total paid (KES)**. Example hint: buying 10 kg and selling per gram? Enter 10 and 1000 to add 10,000 g.
4. Enter **Selling price per {unit} (VAT incl.)** and **Buying price per {unit}**. Both must be greater than 0.
5. Under **New selling price applies to** choose **All stock on hand (everything sells at the new price)** or **This batch only (older batches keep their price)**.
6. Optionally tick **Allow wholesale**, then set **Min items for wholesale** (at least 2, whole units) and **Wholesale price per {unit} (VAT incl.)** - it must be below the selling price.
7. Optionally add **Note**, **Seller name**, **Seller phone** and **Receipt (PDF or photo)** (up to 10 MB).
8. Check the preview (**Current x + y = new stock z**) and tap **Restock**. Success notice: "{name}: +{qty} restocked. New stock: {q}."

## Bulk restock
Tap **Restock Item** to open **Restock item** ("Find a product, then add the units you received."). Search and pick the **Product**, then in the table enter quantities and prices per variant. Tick **Bulk** for variants bought in bulk and use the subfields: bulk qty, factor, total paid, buying price, wholesale from and wholesale price. Leave a quantity blank for variants you did not receive. Choose whether the new price applies to **All stock on hand** or **Only the batches in this restock**, then submit.

## Stock batches and prices
Each restock creates a batch (oldest batch sells first). Buying prices never change; selling prices change only when a restock reprices all stock. Use **View Stock** on an inventory row to see batches and open the **Restock History**.

## Common errors and fixes
- "Enter a quantity" / "At least 1" - enter a received quantity of 1 or more.
- "Set a selling price" / "Set a buying price" / "Must be greater than 0" - both prices are required and must be above zero.
- "Set the wholesale price" / "Must be below the selling price" - lower the wholesale price below the selling price.
- "Set the minimum wholesale quantity" / "At least 2" / "Whole units only" - use a whole number of 2 or more.
- "Enter bulk quantity and conversion factor" - fill bulk quantity and the conversion factor, or untick bulk.
- "Enter a valid phone number" - enter the seller phone (e.g. 0712 345 678) or clear it.
- "Receipt must be 10 MB or smaller" - upload a smaller receipt file.
- "Enter a received quantity for at least one item." - in bulk restock, fill at least one quantity.
- "Failed to restock product" / "Failed to restock items" - check your connection and retry.
