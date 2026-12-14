package ke.ac.kisii.library.service.author.impl;

import ke.ac.kisii.library.dto.request.AuthorInput;
import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.AuthorResponse;
import ke.ac.kisii.library.dto.response.PagedResponse;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.mapper.author.AuthorMapper;
import ke.ac.kisii.library.repository.author.AuthorRepository;
import ke.ac.kisii.library.service.author.AuthorService;
import ke.ac.kisii.library.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthorServiceImpl implements AuthorService {

    private final AuthorRepository authors;
    private final AuthorMapper mapper;

    @Override
    public PagedResponse<AuthorResponse> listAuthors(PageQuery pageQuery) {
        var page = authors.findAll(Paging.of(pageQuery, Sort.by("name", "id")));
        return Paging.toResponse(page, pageQuery, mapper::toResponse);
    }

    @Override
    @Transactional
    public AuthorResponse createAuthor(AuthorInput input) {
        return mapper.toResponse(authors.save(mapper.toEntity(input)));
    }

    @Override
    public AuthorResponse getAuthor(Long authorId) {
        return authors.findById(authorId)
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.of("Author", authorId));
    }
}