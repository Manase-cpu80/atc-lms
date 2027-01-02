package tz.ac.atc.lms.admin;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import tz.ac.atc.lms.user.Admin;
import tz.ac.atc.lms.user.OnboardingCatalogue;
import tz.ac.atc.lms.user.UserRepository;

class AdminAccountServiceTest {
    @Test
    void refusesToDisableAnAdminWhenRepositoryReportsOnlyOneEnabledAdmin() {
        UserRepository users = mock(UserRepository.class);
        Admin actor = mock(Admin.class);
        Admin target = mock(Admin.class);
        when(users.findById(1L)).thenReturn(Optional.of(actor));
        when(users.findById(2L)).thenReturn(Optional.of(target));
        when(actor.isEnabled()).thenReturn(true);
        when(target.isEnabled()).thenReturn(true);
        when(users.countEnabledAdmins()).thenReturn(1L);
        AdminAccountService service =
                new AdminAccountService(
                        users,
                        mock(PasswordResetTokenRepository.class),
                        mock(PasswordEncoder.class),
                        mock(OnboardingCatalogue.class),
                        mock(AcademicCatalogueService.class),
                        Clock.systemUTC());

        assertThrows(AccessDeniedException.class, () -> service.setEnabled(1L, 2L, false));
    }
}
