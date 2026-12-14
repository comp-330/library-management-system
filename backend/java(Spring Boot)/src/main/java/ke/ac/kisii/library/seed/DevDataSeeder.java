package ke.ac.kisii.library.seed;

import ke.ac.kisii.library.entity.author.Author;
import ke.ac.kisii.library.entity.book.Book;
import ke.ac.kisii.library.entity.category.Category;
import ke.ac.kisii.library.entity.member.Member;
import ke.ac.kisii.library.enums.MemberType;
import ke.ac.kisii.library.enums.Role;
import ke.ac.kisii.library.repository.author.AuthorRepository;
import ke.ac.kisii.library.repository.book.BookRepository;
import ke.ac.kisii.library.repository.category.CategoryRepository;
import ke.ac.kisii.library.repository.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Development data only (SPRING_PROFILES_ACTIVE=dev). All people, emails and ISBNs are synthetic.
 * Passwords come from the environment and are never written to source or logs (D-03).
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevDataSeeder implements ApplicationRunner {

    private final MemberRepository members;
    private final CategoryRepository categories;
    private final AuthorRepository authors;
    private final BookRepository books;
    private final PasswordEncoder passwordEncoder;

    @Value("${SEED_LIBRARIAN_PASSWORD:}")
    private String librarianPassword;

    @Value("${SEED_MEMBER_PASSWORD:}")
    private String memberPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedCatalogue();
        seedMembers();
    }

    private void seedCatalogue() {
        if (categories.count() > 0) {
            log.info("Dev seed: catalogue already present, skipping");
            return;
        }
        Category fiction = categories.save(category("Fiction", "Novels and short stories"));
        Category technology = categories.save(category("Technology", "Computing and software engineering"));
        Category biography = categories.save(category("Biography", "Memoirs and life stories"));
        categories.save(category("Science", "Natural and applied sciences"));

        Author achebe = authors.save(author("Chinua Achebe", "Nigerian novelist."));
        Author ngugi = authors.save(author("Ngũgĩ wa Thiong'o", "Kenyan novelist and academic."));
        Author maathai = authors.save(author("Wangari Maathai", "Kenyan environmental activist and Nobel Peace laureate."));
        Author martin = authors.save(author("Robert C. Martin", "Software engineer and author."));
        Author bloch = authors.save(author("Joshua Bloch", "Software engineer and author."));

        books.save(book("9780000000001", "Things Fall Apart", "Heinemann", 1958, fiction, 3, achebe));
        books.save(book("9780000000002", "No Longer at Ease", "Heinemann", 1960, fiction, 2, achebe));
        books.save(book("9780000000003", "A Grain of Wheat", "Heinemann", 1967, fiction, 2, ngugi));
        // One copy only, so reservation and "no copies available" flows are easy to try.
        books.save(book("9780000000004", "Unbowed", "Knopf", 2006, biography, 1, maathai));
        books.save(book("9780000000005", "Clean Code", "Prentice Hall", 2008, technology, 4, martin));
        books.save(book("9780000000006", "Effective Java", "Addison-Wesley", 2018, technology, 2, bloch));
        log.info("Dev seed: catalogue created");
    }

    private void seedMembers() {
        if (librarianPassword.isBlank()) {
            log.warn("Dev seed: SEED_LIBRARIAN_PASSWORD is not set, librarian accounts were not created");
        } else {
            createMember("LIB/0001", "Test Librarian", "librarian@example.com", "0700000001",
                    MemberType.STAFF, Role.LIBRARIAN, librarianPassword);
        }
        if (memberPassword.isBlank()) {
            log.warn("Dev seed: SEED_MEMBER_PASSWORD is not set, member accounts were not created");
        } else {
            createMember("CS/0001/2022", "Test Student One", "student1@example.com", "0700000011",
                    MemberType.STUDENT, Role.MEMBER, memberPassword);
            createMember("CS/0002/2022", "Test Student Two", "student2@example.com", "0700000012",
                    MemberType.STUDENT, Role.MEMBER, memberPassword);
            createMember("IT/0003/2022", "Test Student Three", "student3@example.com", "0700000013",
                    MemberType.STUDENT, Role.MEMBER, memberPassword);
            createMember("STAFF/0001", "Test Lecturer", "staff1@example.com", "0700000021",
                    MemberType.STAFF, Role.MEMBER, memberPassword);
        }
    }

    private void createMember(String regNo, String fullName, String email, String phone,
                              MemberType type, Role role, String rawPassword) {
        if (members.existsByEmailIgnoreCase(email) || members.existsByRegNoIgnoreCase(regNo)) {
            return;
        }
        Member member = new Member();
        member.setRegNo(regNo);
        member.setFullName(fullName);
        member.setEmail(email);
        member.setPhone(phone);
        member.setMemberType(type);
        member.setRole(role);
        member.setPasswordHash(passwordEncoder.encode(rawPassword));
        members.save(member);
        log.info("Dev seed: created {} {}", role, email);
    }

    private static Category category(String name, String description) {
        Category category = new Category();
        category.setName(name);
        category.setDescription(description);
        return category;
    }

    private static Author author(String name, String bio) {
        Author author = new Author();
        author.setName(name);
        author.setBio(bio);
        return author;
    }

    private static Book book(String isbn, String title, String publisher, int year,
                             Category category, int copies, Author author) {
        Book book = new Book();
        book.setIsbn(isbn);
        book.setTitle(title);
        book.setPublisher(publisher);
        book.setPublishedYear(year);
        book.setCategoryId(category.getId());
        book.setTotalCopies(copies);
        book.setAvailableCopies(copies);
        book.getAuthorIds().add(author.getId());
        return book;
    }
}