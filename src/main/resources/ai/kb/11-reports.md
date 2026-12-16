id: reports
module: reports
permission: reports:view
screens: reports, /app/reports
title: Reports: sales, products, inventory and profit
keywords: report, reports, overview, revenue, gross profit, net profit, expenses, buying cost, export, csv, json, pdf, profit tab, inventory report, sales report, top selling, date range, today, 7 days, 30 days, 90 days
---
**Reports** shows business performance. You need the `reports:view` permission.

## Tabs
- **Overview**: KPIs for Revenue, Buying cost, Gross profit, Expenses and Net profit, plus Revenue trend, Sales by product, Payment methods and Busiest days of week.
- **Sales**: Daily revenue & transactions, Average sale per day, Cumulative revenue and Daily sales.
- **Products**: Revenue by product, Top selling products and All products (filter **Restocked only** / **Not restocked**).
- **Inventory**: Stock levels and Stock status (**Threshold: below {n} units**, In stock / Low / Out of stock).
- **Profit**: choose a date range and optionally specific products. Profit = selling price minus buying cost. Expenses are subtracted to get net profit. Tables show **Profit by product — {range}**, **Expenses in range** and **Net profit ({range})**.

## Change the period and export
- On the first four tabs use presets **Today**, **7 days**, **30 days**, **90 days** or set **From** and **To** dates. The **Profit** tab has its own From/To dates (defaults to the current month).
- Export with **CSV**, **JSON** or **PDF** (on mobile, open the export menu for **Export CSV**, **Export JSON**, **Export PDF**). CSV files are named like `duka-report-{from}-to-{to}.csv`.

## Troubleshooting
- "Failed to load report data" or "Failed to load profit report" - check your connection and retry.
- Empty charts ("No completed sales in this period.", "No products sold in this period.") mean there is no data for the chosen dates; widen the range.
- "No products match your filters." on the Products tab - clear the search or set the restock filter to all.
- Profit figures only include completed sales, and expenses cover the whole date range across all products.
