package ke.ac.kisii.library.controller.author;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.AuthorInput;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.AuthorResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.service.author.AuthorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/authors")
@RequiredArgsConstructor
public class AuthorController {

    private final AuthorService authorService;

    /** Public read. */
    @GetMapping
    public PagedResponse<AuthorResponse> listAuthors(@Valid PageQuery pageQuery) {
        return authorService.listAuthors(pageQuery);
    }

    /** Librarian only: recommended handling of decision D-07. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Access.LIBRARIAN)
    public AuthorResponse createAuthor(@Valid @RequestBody AuthorInput input) {
        return authorService.createAuthor(input);
    }

    @GetMapping("/{authorId}")
    public AuthorResponse getAuthor(@PathVariable Long authorId) {
        return authorService.getAuthor(authorId);
    }
}