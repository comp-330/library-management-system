package ke.ac.kisii.library.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(LibraryProperties.class)
public class LibraryConfig {

    /** Tests replace this bean with a fixed clock. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}