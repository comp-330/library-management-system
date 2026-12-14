package ke.ac.kisii.library.config;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

/** The single source of "now" and "today". Today is the calendar day in the library's time zone (D-11). */
@Component
@RequiredArgsConstructor
public class LibraryClock {

    private final Clock clock;
    private final LibraryProperties properties;

    public Instant now() {
        return clock.instant();
    }

    public LocalDate today() {
        return toLocalDate(clock.instant());
    }

    public LocalDate toLocalDate(Instant instant) {
        return LocalDate.ofInstant(instant, properties.timeZone());
    }
}