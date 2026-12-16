package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiConfigTestResponse {

    private boolean ok;
    private String status;
    private String message;
    private String reply;
    private long latencyMs;
    private LocalDateTime testedAt;
}
