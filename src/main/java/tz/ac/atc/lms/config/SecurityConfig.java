package tz.ac.atc.lms.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tz.ac.atc.lms.user.UserRepository;

@Configuration
public class SecurityConfig {
    private static final ConcurrentHashMap<String, Attempt> ATTEMPTS = new ConcurrentHashMap<>();

    private final UserRepository users;

    public SecurityConfig(UserRepository users) {
        this.users = users;
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(
                        a ->
                                a.requestMatchers(
                                                "/login",
                                                "/register",
                                                "/password-reset",
                                                "/privacy",
                                                "/css/**",
                                                "/js/**",
                                                "/images/**",
                                                "/error")
                                        .permitAll()
                                        .requestMatchers("/onboarding", "/approval")
                                        .authenticated()
                                        .requestMatchers("/student/**")
                                        .hasRole("STUDENT")
                                        .requestMatchers("/instructor/**")
                                        .hasRole("INSTRUCTOR")
                                        .requestMatchers("/admin/**")
                                        .hasRole("ADMIN")
                                        .requestMatchers("/hod/**")
                                        .hasRole("HEAD_OF_DEPARTMENT")
                                        .anyRequest()
                                        .authenticated())
                .formLogin(
                        f ->
                                f.loginPage("/login")
                                        .successHandler(
                                                (request, response, authentication) -> {
                                                    ATTEMPTS.remove(
                                                            authentication
                                                                    .getName()
                                                                    .toLowerCase(
                                                                            java.util.Locale.ROOT));
                                                    response.sendRedirect("/");
                                                })
                                        .failureHandler(
                                                (request, response, exception) -> {
                                                    String key = request.getParameter("username");
                                                    if (key != null)
                                                        ATTEMPTS.compute(
                                                                key.strip()
                                                                        .toLowerCase(
                                                                                java.util.Locale
                                                                                        .ROOT),
                                                                (k, old) -> {
                                                                    Attempt current =
                                                                            old == null
                                                                                            || Instant
                                                                                                    .now()
                                                                                                    .isAfter(
                                                                                                            old.until)
                                                                                    ? new Attempt(
                                                                                            0,
                                                                                            Instant
                                                                                                    .EPOCH)
                                                                                    : old;
                                                                    return current.count + 1 >= 5
                                                                            ? new Attempt(
                                                                                    5,
                                                                                    Instant.now()
                                                                                            .plusSeconds(
                                                                                                    900))
                                                                            : new Attempt(
                                                                                    current.count
                                                                                            + 1,
                                                                                    current.until);
                                                                });
                                                    response.sendRedirect("/login?error");
                                                })
                                        .permitAll())
                .logout(l -> l.logoutSuccessUrl("/login?logout"))
                .addFilterBefore(
                        new LoginThrottleFilter(), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new AccountStatusFilter(users), AuthorizationFilter.class)
                .build();
    }

    private record Attempt(int count, Instant until) {}

    private static class LoginThrottleFilter
            extends org.springframework.web.filter.OncePerRequestFilter {
        @Override
        protected void doFilterInternal(
                HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            if ("POST".equals(request.getMethod()) && "/login".equals(request.getServletPath())) {
                String key = request.getParameter("username");
                Attempt attempt =
                        key == null
                                ? null
                                : ATTEMPTS.get(key.strip().toLowerCase(java.util.Locale.ROOT));
                if (attempt != null && Instant.now().isBefore(attempt.until)) {
                    response.sendRedirect("/login?error");
                    return;
                }
                if (attempt != null)
                    ATTEMPTS.remove(key.strip().toLowerCase(java.util.Locale.ROOT));
            }
            chain.doFilter(request, response);
        }
    }

    private static class AccountStatusFilter
            extends org.springframework.web.filter.OncePerRequestFilter {
        private final UserRepository users;

        private AccountStatusFilter(UserRepository users) {
            this.users = users;
        }

        @Override
        protected void doFilterInternal(
                HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null
                    && authentication.isAuthenticated()
                    && users.findByEmail(authentication.getName())
                            .filter(user -> !user.isEnabled())
                            .isPresent()) {
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) session.invalidate();
                response.sendRedirect("/login?disabled");
                return;
            }
            chain.doFilter(request, response);
        }
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
