id: products
module: inventory
permission: inventory:view
screens: products, /app/products
title: Products catalog: adding, editing, variants and photos
keywords: product, products, add product, edit product, delete product, variant, variants, sku, photo, photos, main photo, online, offline, active, stock unit, catalog, product name
---
The **Products** page says: "Build your catalog. Prices and stock are set when you restock in Inventory." Products are your catalog items; prices and stock are added later in **Inventory**.

## Add a product
1. Tap **Add Product** (needs the `inventory:create` permission).
2. Enter **Product name** (at least 2 characters; error "At least 2 characters").
3. Optionally set **Stock unit** (e.g. pcs, g, ml), **Description**, and tick **Active**.
4. Add photos under **Photos (up to 3)**: **Add photo**, then crop with Zoom/Rotate and **Use this crop**. JPG, PNG or WebP up to 5 MB. Use **Set main** to choose the photo shown in the list.
5. Tap **Save**. The notice "Product added. Restock it in Inventory to set its price and stock." confirms it was saved.

## Edit or delete
Use the row menu: **Edit** opens **Edit Product**; **Delete** asks to confirm removing the product from the catalog. Past sales keep their records. Deleting needs the `inventory:delete` permission.

## Variants
1. In the product form, turn on **This product has variants (type, size, colour...)**.
2. Under each attribute enter a name (placeholder "Type") and values separated by commas (placeholder "Salad, Solid").
3. Tap **Add attribute** for more attributes, then **Generate variants**.
Common validation: "Each attribute needs a name and at least one value.", "Add at least one attribute with values first."
After variants exist, use **Add variant** on the product row to add one more (enter **Variant label**, e.g. "Salad / 500ml").

## Show a product on your online store
Use the **Online**/**Offline** toggle on the product row. If the product has variants, a dialog lets you tick which variants customers see (**All variants** or individual ones). A product needs at least one photo before it can go online: "Add at least one photo before putting {name} on your store." Then restock it so customers see a price.

## Troubleshooting
- Saved but no price showing? Restock the product in **Inventory**; a product with no stock is not in Inventory yet.
- Photo errors: "Choose an image file (JPG, PNG, WebP)", "Photo must be 5 MB or smaller", "You can add up to 3 photos", "Failed to upload photo". If a notice says only some photos uploaded, edit the product and add the rest.
- Search shows **No products match "{term}"**; clear the search or filter.
- If saving fails with "Failed to load products", "Failed to create product" or "Failed to update product", check your connection and try again.
