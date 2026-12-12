package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** One physical shop location owners can list for their public store. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShopLocation {

    private String name;
    private String address;
    private String phone;
}
