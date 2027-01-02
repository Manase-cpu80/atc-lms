package tz.ac.atc.lms.admin;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FailedSignInRepository extends JpaRepository<FailedSignInEvent, Long> {
    Page<FailedSignInEvent> findAllByOrderByOccurredAtDesc(Pageable pageable);
}
