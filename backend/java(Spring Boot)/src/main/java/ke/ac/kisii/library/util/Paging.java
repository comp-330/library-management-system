package ke.ac.kisii.library.util;

import ke.ac.kisii.library.dto.request.PageQuery;
import ke.ac.kisii.library.dto.response.PagedResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.function.Function;

public final class Paging {

    private Paging() {
    }

    /** API pages are 1-based, Spring Data's are 0-based. */
    public static Pageable of(PageQuery query, Sort sort) {
        return PageRequest.of(query.zeroBasedPage(), query.limit(), sort);
    }

    public static <E, R> PagedResponse<R> toResponse(Page<E> page, PageQuery query, Function<E, R> mapper) {
        return PagedResponse.of(page.getContent().stream().map(mapper).toList(), query, page.getTotalElements());
    }
}