package ke.ac.kisii.library.repository.loan;

/** Projection: how many times a book was borrowed in a period. */
public interface BookLoanCount {

    Long getBookId();

    Long getLoanCount();
}