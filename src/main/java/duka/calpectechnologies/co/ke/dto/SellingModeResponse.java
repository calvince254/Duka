package duka.calpectechnologies.co.ke.dto;

/**
 * Tells a signed-in seller whether they may sell and how many people sell
 * in this tenant, so clients know when a live server connection is required.
 */
public record SellingModeResponse(
        Long userId,
        boolean canSell,
        long sellerCount,
        String syncMode
) {}
