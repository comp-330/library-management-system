package ke.ac.kisii.library.repository.member;

import ke.ac.kisii.library.entity.member.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmailIgnoreCase(String email);

    Optional<Member> findByRegNoIgnoreCase(String regNo);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByRegNoIgnoreCase(String regNo);

    /** Used on every authenticated request (D-15). Empty when the member no longer exists. */
    @Query("select m.active from Member m where m.id = :id")
    Optional<Boolean> findActiveById(@Param("id") Long id);
}