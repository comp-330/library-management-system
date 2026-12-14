package ke.ac.kisii.library.service.ai.impl;

import ke.ac.kisii.library.config.LibraryClock;
import ke.ac.kisii.library.config.LibraryProperties;
import ke.ac.kisii.library.dto.request.CategorizeRequest;
import ke.ac.kisii.library.dto.request.ChatRequest;
import ke.ac.kisii.library.dto.request.ForecastQuery;
import ke.ac.kisii.library.dto.response.BookResponse;
import ke.ac.kisii.library.dto.response.CategorizeResponse;
import ke.ac.kisii.library.dto.response.CategorySuggestion;
import ke.ac.kisii.library.dto.response.ChatResponse;
import ke.ac.kisii.library.dto.response.DemandForecastResponse;
import ke.ac.kisii.library.entity.author.Author;
import ke.ac.kisii.library.entity.book.Book;
import ke.ac.kisii.library.entity.category.Category;
import ke.ac.kisii.library.exception.BadRequestException;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.mapper.book.BookMapper;
import ke.ac.kisii.library.repository.author.AuthorRepository;
import ke.ac.kisii.library.repository.book.BookRepository;
import ke.ac.kisii.library.repository.book.BookSpecifications;
import ke.ac.kisii.library.repository.category.CategoryRepository;
import ke.ac.kisii.library.repository.loan.BookLoanCount;
import ke.ac.kisii.library.repository.loan.LoanRepository;
import ke.ac.kisii.library.repository.member.MemberRepository;
import ke.ac.kisii.library.security.CurrentUser;
import ke.ac.kisii.library.service.ai.AiService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Advisory features built on the library's own data. Nothing here changes inventory, applies a category,
 * or touches an account or payment.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiServiceImpl implements AiService {

    private static final int HISTORY_DAYS = 90;
    private static final int MAX_RESULTS = 10;
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "about", "book", "books", "with", "that", "this", "from", "into",
            "are", "any", "some", "want", "need", "looking", "find", "please", "how", "what", "who");

    private final BookRepository books;
    private final AuthorRepository authors;
    private final CategoryRepository categories;
    private final LoanRepository loans;
    private final MemberRepository members;
    private final BookMapper bookMapper;
    private final LibraryProperties properties;
    private final LibraryClock clock;

    // ---- recommendations ---------------------------------------------------------------------

    @Override
    public List<BookResponse> getBookRecommendations(Long memberId, CurrentUser caller) {
        if (!caller.canAccessMember(memberId) || !members.existsById(memberId)) {
            throw NotFoundException.of("Member", memberId);
        }
        Set<Long> borrowed = new HashSet<>(loans.findBookIdsByMemberId(memberId));
        Set<Long> categoryIds = books.findAllById(borrowed).stream()
                .map(Book::getCategoryId).filter(Objects::nonNull).collect(Collectors.toSet());

        List<BookLoanCount> popular = loans.countLoansSince(clock.now().minus(Duration.ofDays(HISTORY_DAYS)));
        Map<Long, Long> popularity = new HashMap<>();
        popular.forEach(count -> popularity.put(count.getBookId(), count.getLoanCount()));

        // 1) books in categories the member already reads, most borrowed first
        List<Book> picks = new ArrayList<>();
        if (!categoryIds.isEmpty()) {
            picks.addAll(books.findByCategoryIdIn(categoryIds));
            picks.removeIf(book -> borrowed.contains(book.getId()) || book.getAvailableCopies() <= 0);
            picks.sort(Comparator.comparingLong((Book book) -> popularity.getOrDefault(book.getId(), 0L))
                    .reversed().thenComparing(Book::getTitle));
        }
        List<Book> result = new ArrayList<>(picks.stream().limit(MAX_RESULTS).toList());

        // 2) fill the rest with what is popular library-wide
        if (result.size() < MAX_RESULTS) {
            Set<Long> already = result.stream().map(Book::getId).collect(Collectors.toSet());
            List<Long> popularIds = popular.stream().map(BookLoanCount::getBookId)
                    .filter(id -> !borrowed.contains(id) && !already.contains(id)).toList();
            Map<Long, Book> byId = books.findAllById(popularIds).stream()
                    .collect(Collectors.toMap(Book::getId, book -> book));
            for (Long id : popularIds) {
                Book book = byId.get(id);
                if (book != null && book.getAvailableCopies() > 0 && result.size() < MAX_RESULTS) {
                    result.add(book);
                }
            }
        }
        return result.stream().map(bookMapper::toResponse).toList();
    }

    // ---- natural-language search -------------------------------------------------------------

    @Override
    public List<BookResponse> searchBooks(String q) {
        if (q == null || q.isBlank()) {
            throw new BadRequestException("q must not be blank");
        }
        List<String> keywords = keywords(q);
        if (keywords.isEmpty()) {
            keywords = List.of(q.trim().toLowerCase());
        }
        List<Book> candidates = books.findAll(BookSpecifications.matchingAny(keywords),
                PageRequest.of(0, 100, Sort.by("id"))).getContent();

        Set<Long> authorIds = candidates.stream().flatMap(book -> book.getAuthorIds().stream())
                .collect(Collectors.toSet());
        Map<Long, String> authorNames = authors.findAllById(authorIds).stream()
                .collect(Collectors.toMap(Author::getId, author -> author.getName().toLowerCase()));

        List<String> terms = keywords;
        Map<Long, Integer> scores = new HashMap<>();
        for (Book book : candidates) {
            String title = book.getTitle().toLowerCase();
            String rest = ((book.getDescription() == null ? "" : book.getDescription()) + " "
                    + (book.getIsbn() == null ? "" : book.getIsbn()) + " "
                    + book.getAuthorIds().stream().map(id -> authorNames.getOrDefault(id, ""))
                    .collect(Collectors.joining(" "))).toLowerCase();
            int score = 0;
            for (String term : terms) {
                if (title.contains(term)) {
                    score += 2; // a title hit counts double
                }
                if (rest.contains(term)) {
                    score += 1;
                }
            }
            scores.put(book.getId(), score);
        }
        return candidates.stream()
                .sorted(Comparator.comparingInt((Book book) -> scores.get(book.getId())).reversed()
                        .thenComparing(Book::getTitle))
                .limit(MAX_RESULTS)
                .map(bookMapper::toResponse)
                .toList();
    }

    // ---- demand forecast ---------------------------------------------------------------------

    @Override
    public List<DemandForecastResponse> forecastBookDemand(ForecastQuery query) {
        int horizon = query.horizonDays();
        var since = clock.now().minus(Duration.ofDays(HISTORY_DAYS));
        List<BookLoanCount> counts = query.categoryId() == null
                ? loans.countLoansSince(since)
                : loans.countLoansSinceInCategory(since, query.categoryId());
        LocalDate forecastPeriod = clock.today().plusDays(horizon);

        return counts.stream().limit(20).map(count -> {
            double borrowed = count.getLoanCount();
            double estimate = borrowed / HISTORY_DAYS * horizon; // recent borrowing rate projected forward
            double confidence = borrowed / (borrowed + 10.0);    // more history, more confidence, never 1
            return new DemandForecastResponse(count.getBookId(), forecastPeriod,
                    round(estimate, 1), round(confidence, 2));
        }).toList();
    }

    // ---- category suggestions ----------------------------------------------------------------

    @Override
    public CategorizeResponse suggestBookCategories(CategorizeRequest request) {
        Set<String> text = new HashSet<>(keywords(Stream.of(
                        request.title(), request.description(), request.publisher(),
                        request.authorNames() == null ? "" : String.join(" ", request.authorNames()))
                .filter(Objects::nonNull).collect(Collectors.joining(" "))).stream().map(AiServiceImpl::stem).toList());

        List<CategorySuggestion> suggestions = new ArrayList<>();
        for (Category category : categories.findAll()) {
            Set<String> nameWords = stems(category.getName());
            Set<String> descriptionWords = stems(category.getDescription());
            int score = 0;
            for (String word : nameWords) {
                if (text.contains(word)) {
                    score += 2;
                }
            }
            for (String word : descriptionWords) {
                if (text.contains(word)) {
                    score += 1;
                }
            }
            if (score > 0) {
                suggestions.add(new CategorySuggestion(category.getId(), category.getName(),
                        round(score / (score + 2.0), 2)));
            }
        }
        suggestions.sort(Comparator.comparing(CategorySuggestion::confidence).reversed());
        return new CategorizeResponse(suggestions.stream().limit(3).toList());
    }

    // ---- support assistant -------------------------------------------------------------------

    @Override
    public ChatResponse chatWithLibraryAssistant(ChatRequest request, CurrentUser caller) {
        String conversationId = request.conversationId() != null && !request.conversationId().isBlank()
                ? request.conversationId() : UUID.randomUUID().toString();
        String question = request.message().toLowerCase();

        String answer;
        String source;
        if (containsAny(question, "renew", "extend")) {
            answer = "A loan can be renewed up to " + properties.maxRenewals() + " times, and each renewal adds "
                    + properties.renewalPeriodDays() + " days. A book that another member has reserved cannot be renewed.";
            source = "Renewal policy";
        } else if (containsAny(question, "fine", "overdue", "late", "penalt")) {
            answer = "A book returned after its due date is fined KES " + properties.dailyFineRate().toPlainString()
                    + " for each day it is late. Unpaid fines stop you from borrowing until they are paid.";
            source = "Fines policy";
        } else if (containsAny(question, "reserv", "hold", "queue")) {
            answer = "If every copy is out you can reserve a book and join the queue. When a copy is ready it is held for you for "
                    + properties.reservationHoldHours() + " hours.";
            source = "Reservation policy";
        } else if (containsAny(question, "borrow", "loan", "due", "how long", "how many")) {
            answer = "Books are loaned for " + properties.loanPeriodDays() + " days, and you can have up to "
                    + properties.maxConcurrentLoans() + " books on loan at the same time.";
            source = "Loan policy";
        } else if (containsAny(question, "hour", "open", "close", "where", "location")) {
            answer = "I do not have the library's opening hours or location. Please ask at the library desk.";
            source = "General information";
        } else {
            answer = "I can answer questions about borrowing, renewals, reservations and fines. "
                    + "For anything about your account or a payment, please use the library system or ask a librarian.";
            source = "General information";
        }
        return new ChatResponse(answer, conversationId, List.of(source));
    }

    // ---- text helpers ------------------------------------------------------------------------

    private static List<String> keywords(String text) {
        return Arrays.stream(text.toLowerCase().split("[^\\p{L}\\p{N}]+"))
                .filter(word -> word.length() >= 3 && !STOP_WORDS.contains(word))
                .distinct().limit(8).toList();
    }

    private static Set<String> stems(String text) {
        if (text == null) {
            return Set.of();
        }
        return keywords(text).stream().map(AiServiceImpl::stem).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** Crude plural handling so "novels" matches "novel". */
    private static String stem(String word) {
        return word.length() > 3 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word;
    }

    private static boolean containsAny(String text, String... needles) {
        return Arrays.stream(needles).anyMatch(text::contains);
    }

    private static double round(double value, int places) {
        double factor = Math.pow(10, places);
        return Math.round(value * factor) / factor;
    }
}