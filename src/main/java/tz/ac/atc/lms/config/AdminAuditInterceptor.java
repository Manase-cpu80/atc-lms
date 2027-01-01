package tz.ac.atc.lms.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import tz.ac.atc.lms.admin.AdminAuditService;

@Component
public class AdminAuditInterceptor implements HandlerInterceptor {
    private final AdminAuditService audit;

    public AdminAuditInterceptor(AdminAuditService audit) {
        this.audit = audit;
    }

    @Override
    public void afterCompletion(
            HttpServletRequest request,
            HttpServletResponse response,
            Object handler,
            Exception exception) {
        String method = request.getMethod();
        String path = request.getRequestURI();
        if (exception == null
                && response.getStatus() < 400
                && path.startsWith("/admin/")
                && ("POST".equals(method)
                        || "PUT".equals(method)
                        || "PATCH".equals(method)
                        || "DELETE".equals(method))
                && request.getUserPrincipal() != null) {
            audit.record(request.getUserPrincipal().getName(), method, path);
        }
    }
}
