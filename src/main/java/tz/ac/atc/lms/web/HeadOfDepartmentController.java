package tz.ac.atc.lms.web;

import java.security.Principal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import tz.ac.atc.lms.admin.HeadOfDepartmentService;
import tz.ac.atc.lms.user.HeadOfDepartment;
import tz.ac.atc.lms.user.User;
import tz.ac.atc.lms.user.UserService;

@Controller
public class HeadOfDepartmentController {
    private final HeadOfDepartmentService department;
    private final UserService users;

    public HeadOfDepartmentController(HeadOfDepartmentService department, UserService users) {
        this.department = department;
        this.users = users;
    }

    @GetMapping({"/hod", "/hod/modules"})
    String modules(Principal principal, Model model) {
        User user = users.findByEmail(principal.getName());
        if (!(user instanceof HeadOfDepartment head) || !head.isEnabled())
            throw new AccessDeniedException("Head of department access is required");
        model.addAttribute("user", head);
        model.addAttribute("modules", department.modules(head.getId()));
        model.addAttribute("activeItem", "My department");
        return "hod-modules";
    }
}
