package ke.ac.kisii.library.adapter.registry;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/** Synthetic registry for development and tests. Replace with a real client when the registry API is known. */
@Component
@ConditionalOnProperty(prefix = "library.adapters", name = "registry", havingValue = "stub", matchIfMissing = true)
public class StubStudentRegistryClient implements StudentRegistryClient {

    private static final Map<String, Boolean> REGISTRY = Map.of(
            "CS/0001/2022", true,
            "CS/0002/2022", true,
            "IT/0003/2022", true,
            "CS/0099/2020", false);

    @Override
    public Optional<Boolean> findEnrollment(String regNo) {
        return Optional.ofNullable(REGISTRY.get(regNo.trim().toUpperCase()));
    }
}