package ke.ac.kisii.library.service.external;

import ke.ac.kisii.library.dto.response.StudentVerificationResponse;

public interface StudentVerificationService {

    /**
     * Blank regNo: BadRequestException (400). Unknown to the registry: NotFoundException (404).
     * Known but not enrolled: 200 with enrolled = false (decision D-12).
     */
    StudentVerificationResponse verifyStudentEnrollment(String regNo);
}