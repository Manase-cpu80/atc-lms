package tz.ac.atc.lms.config;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import tz.ac.atc.lms.admin.AdminSystemSettingsService;

@ControllerAdvice
public class BrandingViewAdvice {
    private final AdminSystemSettingsService settings;

    public BrandingViewAdvice(AdminSystemSettingsService settings) {
        this.settings = settings;
    }

    @ModelAttribute("branding")
    public AdminSystemSettingsService.Branding branding() {
        return settings.branding();
    }
}
