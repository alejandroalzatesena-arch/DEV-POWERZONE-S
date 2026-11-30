package app.powerzone.admin;

import app.powerzone.admin.dto.AdminKpiResponse;
import app.powerzone.common.SecurityUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminRepository adminRepository;

    public AdminController(AdminRepository adminRepository) {
        this.adminRepository = adminRepository;
    }

    @GetMapping("/kpis")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public AdminKpiResponse kpis() {
        return adminRepository.kpis(SecurityUtils.currentGymId());
    }
}
