package tz.ac.atc.lms.admin;

import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserRepository;

@Service
public class AdminAuditService {
    private final AdminAuditEventRepository events;
    private final UserRepository users;

    public AdminAuditService(AdminAuditEventRepository events, UserRepository users) {
        this.events = events;
        this.users = users;
    }

    @Transactional
    public void record(String actorEmail, String method, String path) {
        User actor = users.findByEmail(actorEmail).orElse(null);
        if (actor instanceof Admin admin && admin.isEnabled()) {
            String safePath = path == null ? "" : path.replaceAll("[^A-Za-z0-9/_{}.-]", "");
            events.save(
                    new AdminAuditEvent(actor.getEmail(), method + " " + safePath, Instant.now()));
        }
    }

    @Transactional(readOnly = true)
    public Page<AdminAuditEvent> latest(int page, int size) {
        return events.findAllByOrderByOccurredAtDesc(
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
    }
}
