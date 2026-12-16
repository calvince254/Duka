id: sales-history
module: sales
permission: sales:view
screens: sales, /app/sales, sales history
title: Sales History, receipts and refunds
keywords: sales history, sales list, receipt, download receipt, refund, process refund, refund reason, voided, completed, walk-in, payment status, sale details
---
**Sales History** shows "Every sale recorded at the till, newest first. Search by receipt, customer or payment."

## Find and open a sale
1. Use **Search receipt, customer or payment...** or the status filter (**All statuses**, **Completed**, **Refunded**, **Voided**).
2. Tap **View** to open **Sale Details - {receipt}**, which shows items, **Subtotal (excl. VAT)**, **VAT (16% incl.)** and payment details.
3. Use **Receipt** or **Download Receipt** to save or print the customer receipt.

## Process a refund
1. **Refund** is available only for **Completed** sales and only if your role has the `sales:refund` permission.
2. Tap **Refund** to open **Process Refund - Refunding sale: {receipt}**.
3. Type the **Reason for refund** (required) and tap **Process Refund**. The sale status changes to **Refunded** and stock is returned.

## Troubleshooting
- "No sales found" - no sales yet; record one in **New Sale**.
- "No sales match your filters." - clear the search or set the status filter back to **All statuses**.
- "Failed to process refund" or "Failed to load sales" - check your connection and retry.
- If **Refund** is missing, the sale is not Completed or your role lacks the refund permission - ask the shop owner.
