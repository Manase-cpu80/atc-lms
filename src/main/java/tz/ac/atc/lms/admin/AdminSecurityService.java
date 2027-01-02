package tz.ac.atc.lms.admin;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminSecurityService {
    private static final DateTimeFormatter EAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm")
                    .withZone(ZoneId.of("Africa/Dar_es_Salaam"));
    private final UserRepository users;
    private final FailedSignInRepository failures;
    private final SessionRegistry sessions;

    public AdminSecurityService(
            UserRepository users, FailedSignInRepository failures, SessionRegistry sessions) {
        this.users = users;
        this.failures = failures;
        this.sessions = sessions;
    }

    @Transactional(readOnly = true)
    public Page<FailedSignInRow> failedSignIns(long adminId, int page) {
        requireAdmin(adminId);
        return failures.findAllByOrderByOccurredAtDesc(PageRequest.of(Math.max(page, 0), 50))
                .map(
                        event ->
                                new FailedSignInRow(
                                        event.getAttemptedEmail(),
                                        event.getRemoteAddress(),
                                        EAT.format(event.getOccurredAt())));
    }

    public List<SessionRow> activeSessions(long adminId, String currentSessionId) {
        Admin admin = requireAdmin(adminId);
        List<SessionRow> rows = new ArrayList<>();
        for (Object principal : sessions.getAllPrincipals()) {
            if (!principalEmail(principal).equalsIgnoreCase(admin.getEmail())) continue;
            for (SessionInformation session : sessions.getAllSessions(principal, true)) {
                rows.add(
                        new SessionRow(
                                session.getSessionId().equals(currentSessionId),
                                EAT.format(session.getLastRequest().toInstant()),
                                session.isExpired()));
            }
        }
        return rows;
    }

    public int endOtherSessions(long adminId, String currentSessionId) {
        Admin admin = requireAdmin(adminId);
        int ended = 0;
        for (Object principal : sessions.getAllPrincipals()) {
            if (!principalEmail(principal).equalsIgnoreCase(admin.getEmail())) continue;
            for (SessionInformation session : sessions.getAllSessions(principal, true)) {
                if (!session.getSessionId().equals(currentSessionId) && !session.isExpired()) {
                    session.expireNow();
                    sessions.removeSessionInformation(session.getSessionId());
                    ended++;
                }
            }
        }
        return ended;
    }

    private Admin requireAdmin(long id) {
        User user = users.findById(id).orElseThrow();
        if (!(user instanceof Admin admin) || !admin.isEnabled())
            throw new AccessDeniedException("Administrator access is required");
        return admin;
    }

    private static String principalEmail(Object principal) {
        if (principal instanceof UserDetails details) return details.getUsername();
        return principal instanceof String string ? string : "";
    }

    public record FailedSignInRow(String email, String remoteAddress, String occurredAt) {}

    public record SessionRow(boolean current, String lastRequest, boolean expired) {}
}
