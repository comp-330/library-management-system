package ke.ac.kisii.library.dto.response;

import ke.ac.kisii.library.dto.request.PageQuery;

import java.util.List;

/**
 * One generic type for every paged list. It serializes exactly like the contract's
 * BookList, MemberList, LoanList and similar schemas: { data: [...], meta: {...} }.
 */
public record PagedResponse<T>(List<T> data, PageMeta meta) {

    public static <T> PagedResponse<T> of(List<T> data, int page, int limit, long total) {
        return new PagedResponse<>(data, new PageMeta(page, limit, total));
    }

    public static <T> PagedResponse<T> of(List<T> data, PageQuery query, long total) {
        return of(data, query.page(), query.limit(), total);
    }
}