package tz.ac.atc.lms.quiz;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class QuizConfiguration {
    @Bean
    Clock quizClock() {
        return Clock.systemUTC();
    }
}
