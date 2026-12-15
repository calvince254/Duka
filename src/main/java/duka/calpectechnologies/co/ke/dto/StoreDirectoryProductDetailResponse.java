package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** A public product page opened from the directory, with cross-shop suggestions. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoreDirectoryProductDetailResponse {

    private StoreDirectoryProductResponse product;
    private List<StoreDirectoryProductResponse> related;
    private List<StoreDirectoryProductResponse> topSelling;
}
