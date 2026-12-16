id: qr-codes
module: qrcode
permission: qrcode:print|qrcode:generate|inventory:view
screens: inventory, /app/inventory, products, /app/products
title: QR codes and labels for products
keywords: qr, qr code, qr codes, qr labels, label, labels, print, pdf, jpg, qr cart, generate qr codes, stock price, reset qr labels
---
QR labels let you scan a product at the till in **New Sale** instead of searching for it. They are managed from **Inventory**.

## Download labels for one item
1. In **Inventory**, open the **Download** action (or the QR menu) on a product row.
2. For a product with variants, the dialog **Download QR — {name}** asks for **Variant**, **Stock price** and **Number of labels**. You can print at most the units on hand; stock price is needed when the product has more than one price.
3. Choose **JPG** (single QR image), **PDF label sheet**, or **Add to QR cart**.

## Generate labels for many items
1. Select the items in **Inventory** and tap **Generate QR Codes (n)** (needs `qrcode:print`).
2. Choose the format: **Add to QR cart**, **JPG image** or **PDF label sheet**, and optionally include **Stock price**.
3. Open **QR Cart (n)** to review labels, choose **Download PDF (n)** or **Clear cart**. Everything in the cart prints on one PDF sheet and the cart clears after download.

## Reset labels
Use **Reset** on an item to confirm **Reset QR Labels**. This resets the printed label count so the next generation prints all units again.

## Validation and errors
- "No stock on hand to label" - restock the product first; labels cannot exceed units in stock.
- "Only {max} in stock" - lower the **Number of labels**.
- "Select a variant" / "Enter at least 1" / "Whole labels only" - choose a variant and a whole number of labels.
- "Please select products to generate QR codes" - tick at least one item first.
- "All selected items already have QR labels. Add stock or reset labels to reprint." - reset labels for the item or add stock.
- "Failed to generate QR labels" / "Failed to download QR" - check your connection and try again.
