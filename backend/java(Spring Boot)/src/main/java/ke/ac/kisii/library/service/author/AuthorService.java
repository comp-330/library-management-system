package ke.ac.kisii.library.service.author;

import ke.ac.kisii.library.dto.request.AuthorInput;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.AuthorResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;

public interface AuthorService {

    PagedResponse<AuthorResponse> listAuthors(PageQuery pageQuery);

    AuthorResponse createAuthor(AuthorInput input);

    AuthorResponse getAuthor(Long authorId);
}