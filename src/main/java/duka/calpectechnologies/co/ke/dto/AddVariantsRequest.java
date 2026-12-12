package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AddVariantsRequest {

    @NotEmpty(message = "Add at least one variant label")
    private List<String> labels;
}
