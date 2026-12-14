package ke.ac.kisii.library.service.external.impl;

import ke.ac.kisii.library.adapter.registry.StudentRegistryClient;
import ke.ac.kisii.library.dto.response.StudentVerificationResponse;
import ke.ac.kisii.library.exception.BadRequestException;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.service.external.StudentVerificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StudentVerificationServiceImpl implements StudentVerificationService {

    private final StudentRegistryClient registry;

    @Override
    public StudentVerificationResponse verifyStudentEnrollment(String regNo) {
        if (regNo == null || regNo.isBlank()) {
            throw new BadRequestException("regNo is required");
        }
        String normalized = regNo.trim();
        boolean enrolled = registry.findEnrollment(normalized)
                .orElseThrow(() -> NotFoundException.of("Student", normalized));
        return new StudentVerificationResponse(normalized, enrolled);
    }
}