package ke.ac.kisii.library.mapper.author;

import ke.ac.kisii.library.dto.request.AuthorInput;
import ke.ac.kisii.library.dto.response.AuthorResponse;
import ke.ac.kisii.library.entity.author.Author;
import org.springframework.stereotype.Service;

@Service
public class AuthorMapper {

    public AuthorResponse toResponse(Author author) {
        return new AuthorResponse(author.getId(), author.getName(), author.getBio());
    }

    public Author toEntity(AuthorInput input) {
        Author author = new Author();
        author.setName(input.name().trim());
        author.setBio(input.bio());
        return author;
    }
}