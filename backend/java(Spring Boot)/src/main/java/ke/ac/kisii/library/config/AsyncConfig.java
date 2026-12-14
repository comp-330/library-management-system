package ke.ac.kisii.library.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on @Async (event listeners) and @Scheduled (reservation expiry). Virtual threads are set in application.yml. */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {
}