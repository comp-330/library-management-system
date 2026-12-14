package ke.ac.kisii.library.adapter.registry;

import java.util.Optional;

public interface StudentRegistryClient {

    /** Empty = the registry does not know this registration number. Otherwise whether the student is enrolled. */
    Optional<Boolean> findEnrollment(String regNo);
}