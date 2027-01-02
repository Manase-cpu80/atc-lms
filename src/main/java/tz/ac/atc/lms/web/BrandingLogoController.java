package tz.ac.atc.lms.web;

import java.io.IOException;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import tz.ac.atc.lms.admin.AdminSystemSettingsService;

@Controller
public class BrandingLogoController {
    private final AdminSystemSettingsService settings;
    private final ResourceLoader resources;

    public BrandingLogoController(AdminSystemSettingsService settings, ResourceLoader resources) {
        this.settings = settings;
        this.resources = resources;
    }

    @GetMapping("/branding/logo")
    ResponseEntity<byte[]> logo() throws IOException {
        AdminSystemSettingsService.LogoAsset asset = settings.activeLogo();
        byte[] data;
        String contentType;
        if (asset == null) {
            data =
                    resources
                            .getResource("classpath:/static/images/atc-logo.png")
                            .getContentAsByteArray();
            contentType = MediaType.IMAGE_PNG_VALUE;
        } else {
            data = asset.data();
            contentType = asset.contentType();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .cacheControl(CacheControl.noCache())
                .body(data);
    }
}
