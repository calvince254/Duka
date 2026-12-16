id: expenses
module: expenses
permission: expenses:view
screens: expenses, /app/expenses
title: Recording and managing expenses
keywords: expense, expenses, new expense, edit expense, delete expense, category, packaging, electricity, rent, transport, salaries, water, internet, amount, date spent, month
---
The **Expenses** page says: "Money spent running the duka — packaging, electricity, transport and more."

## Record an expense
Needs the `expenses:create` permission.
1. Tap **+ New Expense**.
2. Fill **Date spent** ("Choose the date the money was spent."), **Amount (Ksh)** ("Enter the amount spent." / "Amount must be greater than zero."), **Category** (placeholder "e.g. Packaging") and optionally **Description** (max 300 characters).
3. Suggested categories include Packaging, Electricity, Rent, Transport, Salaries, Water and Internet; you can type your own.
4. Tap **Record Expense**.

## Find, edit or delete
- Search by description or category, filter by **All categories**, or pick a month (last 24 months are available).
- Use the row actions to **Edit Expense** or delete it (needs `expenses:delete`). Deleting asks to confirm **Delete expense?** - it cannot be undone and removes the expense from that month's profit report.
- Empty month: "No expenses recorded for this month." - add one with **+ New Expense**.

## Troubleshooting
- "Failed to load expenses", "Failed to save expense" or "Failed to delete expense" - check your connection and retry.
- If the save button is disabled, check the hint above it: "Choose the expense date to save.", "Enter a category to save." or "Enter an amount greater than zero to save."
- If **+ New Expense**, edit or delete is missing, your role lacks that permission - ask the shop owner.
