package ke.ac.kisii.library.repository.author;

import ke.ac.kisii.library.entity.author.Author;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthorRepository extends JpaRepository<Author, Long> {
}