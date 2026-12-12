package duka.calpectechnologies.co.ke.dto;

import lombok.Data;

import java.util.List;

/**
 * Publish/unpublish request raised from the products list. When variantIds is
 * omitted the whole product (all variants) is affected.
 */
@Data
public class ProductOnlineRequest {
    private Boolean online;
    private List<Long> variantIds;
}
