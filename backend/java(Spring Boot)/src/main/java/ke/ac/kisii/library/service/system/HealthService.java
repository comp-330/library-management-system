package ke.ac.kisii.library.service.system;

import ke.ac.kisii.library.dto.response.HealthResponse;

public interface HealthService {

    /** Runs a real database check. Throws ServiceUnavailableException (503) if it fails. */
    HealthResponse checkHealth();
}