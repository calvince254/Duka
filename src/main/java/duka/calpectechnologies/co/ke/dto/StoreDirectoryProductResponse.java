package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** A public product result together with the shop that sells it. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoreDirectoryProductResponse {

    private String businessName;
    private String slug;
    private List<String> businessTypes;
    private StoreProductResponse product;
}
