package ke.ac.kisii.library.repository.book;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import ke.ac.kisii.library.entity.author.Author;
import ke.ac.kisii.library.entity.book.Book;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public final class BookSpecifications {

    private BookSpecifications() {
    }

    /** Free-text match on title, ISBN or author name, plus an optional category filter. */
    public static Specification<Book> matching(String q, Long categoryId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                predicates.add(textMatch(root, query, cb, like(q.trim()), false));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("categoryId"), categoryId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** True when ANY of the keywords appears in the title, description, ISBN or an author name. */
    public static Specification<Book> matchingAny(Collection<String> keywords) {
        return (root, query, cb) -> {
            Predicate[] any = keywords.stream()
                    .map(keyword -> textMatch(root, query, cb, like(keyword), true))
                    .toArray(Predicate[]::new);
            return any.length == 0 ? cb.disjunction() : cb.or(any);
        };
    }

    private static Predicate textMatch(Root<Book> root, CriteriaQuery<?> query, CriteriaBuilder cb,
                                       String pattern, boolean includeDescription) {
        Subquery<Long> authorMatch = query.subquery(Long.class);
        Root<Author> author = authorMatch.from(Author.class);
        authorMatch.select(author.<Long>get("id")).where(
                cb.like(cb.lower(author.<String>get("name")), pattern, '\\'),
                cb.isMember(author.<Long>get("id"), root.<Set<Long>>get("authorIds")));

        List<Predicate> any = new ArrayList<>();
        any.add(cb.like(cb.lower(root.<String>get("title")), pattern, '\\'));
        any.add(cb.like(cb.lower(root.<String>get("isbn")), pattern, '\\'));
        if (includeDescription) {
            any.add(cb.like(cb.lower(root.<String>get("description")), pattern, '\\'));
        }
        any.add(cb.exists(authorMatch));
        return cb.or(any.toArray(Predicate[]::new));
    }

    private static String like(String text) {
        String escaped = text.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}