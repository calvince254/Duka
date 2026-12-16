id: sell-pos
module: sales
permission: sales:create
screens: sell, /app/sell, new sale
title: Selling at the till (New Sale)
keywords: sell, sale, new sale, pos, till, checkout, scan, scanner, cart, discount, cash, mpesa, m-pesa, card, change, receipt, wholesale, out of stock, sell button, confirm sale
---
The **New Sale** screen says: "Scan items or tap products to build the sale. Press / to search."

## Build the cart
1. Search products in **Search products...** (press `/` to focus the search), tap a category chip, or tap a product card. Tick **Show out of stock (n)** if you need to see items out of stock.
2. To scan, tap **Scan & Sell** and point the camera at a product QR label, or type the code in **Or type a product code / SKU** and tap **Add**. If the camera is not available, type the code instead.
3. If a product has variants or several prices, pick the option or price in the dialog that opens (**{name} · choose price**).
4. In the cart you can remove or adjust lines, tap **Clear** to empty it, and enter a **Discount (Ksh)** if needed. Wholesale prices apply automatically when the quantity reaches the wholesale minimum (shown by the **Wholesale** badge and "{n} more for wholesale" hint).

## Take payment
1. Choose **Cash**, **M-Pesa** or **Card**.
2. For Cash, enter the amount in **Amount received** or tap **Exact** (or a quick amount). The screen shows **Change to give: Ksh x** or **Short by Ksh x**.
3. Tap **Sell · Ksh x** to open **Confirm Sale**. For M-Pesa enter the **M-PESA code (optional)**; for Card enter the **Reference (optional)**.
4. Optionally add **Customer name (optional)** and **Customer email (optional)**, then tap **Sell**.
5. The **Sale complete** dialog confirms "Stock has been updated for this sale." Tap **Done**.

Totals show **Subtotal (excl. VAT)**, **VAT (16% incl.)**, **Discount (Ksh)** and **Total**.

## Common errors and fixes
- "Selling is disabled for your account. Ask the business owner to allow you to sell." - the owner must allow you to sell in Settings -> Team or switch to a multi-seller sync mode. You cannot fix this yourself.
- "{name} is out of stock" or "Only {available} of {name} in stock" - lower the quantity or restock in Inventory.
- "No product matches {code}" - check the code/SKU and search for the product by name.
- "Only {available} of {name} in stock at Ksh {price}" - the chosen price batch does not have enough units; pick another price or reduce quantity.
- "Could not hold stock for this cart. Try again." - another seller may have taken the stock; refresh the cart and retry.
- "Failed to complete sale" - check your connection and tap Sell again; do not close the dialog until it finishes.
- Camera errors: "Camera permission denied or unavailable. Type the product code instead." - use the manual code input or allow camera access in your browser.
