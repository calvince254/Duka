package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiConfigRequest {

    @NotBlank(message = "Give this configuration a name")
    @Size(max = 100, message = "Name must be 100 characters or fewer")
    private String name;

    @NotBlank(message = "Choose an AI provider")
    private String provider;

    @Size(max = 300, message = "Base URL must be 300 characters or fewer")
    private String baseUrl;

    @NotBlank(message = "Enter the model name")
    @Size(max = 120, message = "Model name must be 120 characters or fewer")
    private String model;

    // Required on create; blank on update keeps the saved key.
    @Size(max = 400, message = "API key must be 400 characters or fewer")
    private String apiKey;

    @Size(max = 4000, message = "Extra settings must be 4000 characters or fewer")
    private String extraJson;

    private Boolean active;
}
