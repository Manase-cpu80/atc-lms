package tz.ac.atc.lms.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import tz.ac.atc.lms.admin.AcademicCatalogueService;

@Component
public class AcademicCatalogueSeeder implements ApplicationRunner {
    private final AcademicCatalogueService catalogue;

    public AcademicCatalogueSeeder(AcademicCatalogueService catalogue) {
        this.catalogue = catalogue;
    }

    @Override
    public void run(ApplicationArguments args) {
        catalogue.seedOnboardingCatalogue();
    }
}
