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
public class StoreInfoResponse {

    private String businessName;
    private String slug;
    private String currency;
    private String address;
    private List<ShopLocation> locations;
    private String phone;
    private String email;
    private String avatarUrl;
    private List<String> categories;
    private List<String> businessTypes;
    private int productCount;
}
