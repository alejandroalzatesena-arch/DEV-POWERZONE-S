package app.powerzone.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.powerzone.admin.dto.AdminKpiResponse;
import app.powerzone.common.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminControllerTest {
    @Mock AdminRepository repo;
    @InjectMocks AdminController controller;
    @AfterEach void clear(){ TenantContext.clear(); }

    @Test
    void kpisUseCurrentTenant() {
        TenantContext.setGymId(3L);
        when(repo.kpis(3L)).thenReturn(new AdminKpiResponse(1,2,3,4,500,6));
        var k = controller.kpis();
        assertThat(k.activeMembers()).isEqualTo(1);
        assertThat(k.revenueCents30d()).isEqualTo(500);
    }
}
