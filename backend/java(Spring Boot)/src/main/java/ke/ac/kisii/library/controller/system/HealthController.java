package ke.ac.kisii.library.controller.system;

import ke.ac.kisii.library.dto.response.HealthResponse;
import ke.ac.kisii.library.service.system.HealthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final HealthService healthService;

    @GetMapping("/health")
    public HealthResponse checkHealth() {
        return healthService.checkHealth();
    }
}