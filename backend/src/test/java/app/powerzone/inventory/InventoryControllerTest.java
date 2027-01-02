package app.powerzone.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.powerzone.common.TenantContext;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentRequest;
import app.powerzone.inventory.dto.InventoryDtos.EquipmentResponse;
import app.powerzone.inventory.dto.InventoryDtos.GuideRequest;
import app.powerzone.inventory.dto.InventoryDtos.MaintenanceRequest;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

/** Verifica RBAC declarativo y propagacion del tenant en la API de inventario. */
class InventoryControllerTest {

    private final InventoryService service = mock(InventoryService.class);
    private final InventoryController controller = new InventoryController(service);

    @AfterEach
    void clear() { TenantContext.clear(); }

    @Test
    void lecturaRequiereStaffYEscrituraSoloAdministradores() throws Exception {
        PreAuthorize classRule = InventoryController.class.getAnnotation(PreAuthorize.class);
        assertThat(classRule.value()).contains("'ADMIN'", "'SUPER_ADMIN'", "'TRAINER'");

        for (String writeMethod : List.of("create", "update", "updateStatus", "delete",
                "recordMaintenance", "saveGuide")) {
            Method method = java.util.Arrays.stream(InventoryController.class.getMethods())
                    .filter(m -> m.getName().equals(writeMethod)).findFirst().orElseThrow();
            PreAuthorize rule = method.getAnnotation(PreAuthorize.class);
            assertThat(rule).as("metodo %s debe tener @PreAuthorize", writeMethod).isNotNull();
            assertThat(rule.value()).contains("'ADMIN'", "'SUPER_ADMIN'").doesNotContain("'TRAINER'");
        }
    }

    @Test
    void reenviaTenantYParametrosAlServicio() {
        TenantContext.setGymId(42L);
        EquipmentResponse response = new EquipmentResponse(7L, 42L, "EQ-1", "tok", "PZ-EQ:tok",
                "Cinta", "CARDIO", "Sala 1", null, "OPERATIVE", null, null, Instant.EPOCH, Instant.EPOCH);

        when(service.search(42L, "OPERATIVE", "CARDIO", "cinta")).thenReturn(List.of(response));
        when(service.create(eq(42L), any(EquipmentRequest.class))).thenReturn(response);
        when(service.alerts(42L, 7)).thenReturn(List.of());
        when(service.recordMaintenance(eq(42L), eq(7L), any(MaintenanceRequest.class)))
                .thenReturn(mock(app.powerzone.inventory.dto.InventoryDtos.MaintenanceResponse.class));
        when(service.saveGuide(eq(42L), eq(7L), any(GuideRequest.class)))
                .thenReturn(mock(app.powerzone.inventory.dto.InventoryDtos.GuideResponse.class));

        assertThat(controller.list("OPERATIVE", "CARDIO", "cinta")).containsExactly(response);
        assertThat(controller.create(new EquipmentRequest("EQ-1", "Cinta", "CARDIO", "Sala 1",
                null, null, null, null)).getStatusCode().value()).isEqualTo(201);
        assertThat(controller.alerts(7)).isEmpty();
        controller.recordMaintenance(7L, new MaintenanceRequest(LocalDate.now(), "Luis", "Revision",
                BigDecimal.ONE, null, null));
        controller.saveGuide(7L, new GuideRequest("Instrucciones", null, "Seguridad", null, null, null, List.of()));
        controller.maintenance(7L);
        controller.guide(7L);
        controller.byQr("tok");
        controller.get(7L);
        controller.delete(7L);

        verify(service).search(42L, "OPERATIVE", "CARDIO", "cinta");
        verify(service).create(eq(42L), any(EquipmentRequest.class));
        verify(service).alerts(42L, 7);
        verify(service).recordMaintenance(eq(42L), eq(7L), any(MaintenanceRequest.class));
        verify(service).saveGuide(eq(42L), eq(7L), any(GuideRequest.class));
        verify(service).delete(42L, 7L);
    }
}
