package ke.ac.kisii.library.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Paging query parameters shared by every list operation.
 * page is 1-based (default 1); limit defaults to 20 with a maximum of 100.
 */
public record PageQuery(
        @Min(value = 1, message = "page must be at least 1") Integer page,
        @Min(value = 1, message = "limit must be at least 1")
        @Max(value = 100, message = "limit must be at most 100") Integer limit) {

    public static final int DEFAULT_PAGE = 1;
    public static final int DEFAULT_LIMIT = 20;

    public PageQuery {
        page = page == null ? DEFAULT_PAGE : page;
        limit = limit == null ? DEFAULT_LIMIT : limit;
    }

    /** Spring Data pages are 0-based; the API's are 1-based. */
    public int zeroBasedPage() {
        return page - 1;
    }
}