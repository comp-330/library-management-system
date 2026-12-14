package ke.ac.kisii.library.service.system.impl;

import ke.ac.kisii.library.dto.response.HealthResponse;
import ke.ac.kisii.library.exception.ServiceUnavailableException;
import ke.ac.kisii.library.service.system.HealthService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class HealthServiceImpl implements HealthService {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public HealthResponse checkHealth() {
        try {
            jdbcTemplate.queryForObject("select 1", Integer.class);
            return new HealthResponse("ok", "connected");
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException("The database is not reachable", ex);
        }
    }
}