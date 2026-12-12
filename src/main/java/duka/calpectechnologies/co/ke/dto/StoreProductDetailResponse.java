package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoreProductDetailResponse {

    private StoreProductResponse product;
    private List<StoreProductResponse> related;
    private List<StoreProductResponse> topSelling;
}
