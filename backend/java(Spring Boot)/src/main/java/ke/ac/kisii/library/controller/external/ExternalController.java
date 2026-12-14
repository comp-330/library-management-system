package ke.ac.kisii.library.controller.external;

import ke.ac.kisii.library.dto.request.BookInput;
import ke.ac.kisii.library.dto.response.StudentVerificationResponse;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.service.external.IsbnLookupService;
import ke.ac.kisii.library.service.external.StudentVerificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/external")
@RequiredArgsConstructor
public class ExternalController {

    private final IsbnLookupService isbnLookupService;
    private final StudentVerificationService studentVerificationService;

    /** The contract returns a BookInput here, used to pre-fill the add-book form. */
    @GetMapping("/isbn/{isbn}")
    @PreAuthorize(Access.AUTHENTICATED)
    public BookInput lookupBookByIsbn(@PathVariable String isbn) {
        return isbnLookupService.lookupBookByIsbn(isbn);
    }

    /** Public route. Clients URL-encode the slashes in regNo, e.g. CS%2F0001%2F2022. */
    @GetMapping("/students/verify")
    public StudentVerificationResponse verifyStudentEnrollment(@RequestParam String regNo) {
        return studentVerificationService.verifyStudentEnrollment(regNo);
    }
}