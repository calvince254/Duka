package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.AiConfigRequest;
import duka.calpectechnologies.co.ke.dto.AiConfigResponse;
import duka.calpectechnologies.co.ke.dto.AiConfigTestResponse;
import duka.calpectechnologies.co.ke.dto.AiProviderInfo;
import duka.calpectechnologies.co.ke.service.AiConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/platform/ai-configs")
@RequiredArgsConstructor
public class AiConfigController {

    private final AiConfigService aiConfigService;

    @GetMapping
    @PreAuthorize("hasPermission(null, 'platform:ai:view')")
    public ResponseEntity<List<AiConfigResponse>> list() {
        return ResponseEntity.ok(aiConfigService.list());
    }

    @GetMapping("/providers")
    @PreAuthorize("hasPermission(null, 'platform:ai:view')")
    public ResponseEntity<List<AiProviderInfo>> providers() {
        return ResponseEntity.ok(aiConfigService.providers());
    }

    @PostMapping
    @PreAuthorize("hasPermission(null, 'platform:ai:manage')")
    public ResponseEntity<AiConfigResponse> create(@Valid @RequestBody AiConfigRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(aiConfigService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'platform:ai:manage')")
    public ResponseEntity<AiConfigResponse> update(
            @PathVariable Long id, @Valid @RequestBody AiConfigRequest request) {
        return ResponseEntity.ok(aiConfigService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'platform:ai:manage')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        aiConfigService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasPermission(null, 'platform:ai:manage')")
    public ResponseEntity<AiConfigResponse> activate(@PathVariable Long id) {
        return ResponseEntity.ok(aiConfigService.activate(id));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasPermission(null, 'platform:ai:manage')")
    public ResponseEntity<AiConfigResponse> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(aiConfigService.deactivate(id));
    }

    @PostMapping("/{id}/test")
    @PreAuthorize("hasPermission(null, 'platform:ai:manage')")
    public ResponseEntity<AiConfigTestResponse> test(@PathVariable Long id) {
        return ResponseEntity.ok(aiConfigService.test(id));
    }
}
