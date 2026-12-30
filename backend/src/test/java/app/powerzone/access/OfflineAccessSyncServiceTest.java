package app.powerzone.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.powerzone.access.dto.AccessDecision;
import app.powerzone.access.dto.OfflineAttemptRequest;
import app.powerzone.access.dto.OfflineSyncItemResponse;
import app.powerzone.access.dto.OfflineSyncRequest;
import app.powerzone.access.dto.OfflineSyncResponse;
import app.powerzone.access.dto.ValidateAccessRequest;
import app.powerzone.common.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

@ExtendWith(MockitoExtension.class)
class OfflineAccessSyncServiceTest {

    private static final long GYM = 1L;
    private static final Instant OCCURRED = Instant.parse("2026-12-20T08:00:00Z");

    @Mock private AccessService accessService;
    @Mock private QrTokenService qrTokenService;
    @Mock private AccessAttemptRepository attemptRepository;
    @Mock private OfflineAccessSyncRepository syncRepository;
    @Mock private PlatformTransactionManager txManager;
    @Mock private TransactionStatus txStatus;

    private OfflineAccessSyncService service;

    @BeforeEach
    void setUp() {
        lenient().when(txManager.getTransaction(any())).thenReturn(txStatus);
        service = new OfflineAccessSyncService(accessService, qrTokenService,
                attemptRepository, syncRepository, txManager);
    }

    @Test
    @DisplayName("sincroniza intento offline válido y marca auditoria")
    void sincronizaValido() {
        when(syncRepository.findByClientId(GYM, "c1")).thenReturn(Optional.empty());
        when(qrTokenService.verify("token-1")).thenReturn(new QrPayload(50L, GYM, 9L, "jti-1", OCCURRED, OCCURRED));
        when(accessService.validate(eq(GYM), any(ValidateAccessRequest.class)))
                .thenReturn(decision(true, "CHECK_IN", 50L));

        OfflineSyncResponse res = service.sync(GYM, new OfflineSyncRequest(List.of(item("c1", "token-1"))));

        assertThat(res.allowed()).isEqualTo(1);
        assertThat(res.denied()).isZero();
        assertThat(res.items()).extracting(OfflineSyncItemResponse::clientId).containsExactly("c1");
        verify(syncRepository).insert(GYM, "c1", 50L, "jti-1", "ALLOW", "CHECK_IN");
        verify(attemptRepository).markOffline(GYM, "jti-1", OCCURRED);
    }

    @Test
    @DisplayName("reintento con mismo client_id es idempotente")
    void idempotente() {
        when(syncRepository.findByClientId(GYM, "c1"))
                .thenReturn(Optional.of(new OfflineAccessSyncRepository.Entry("c1", "ALLOW", null, OCCURRED)));

        OfflineSyncResponse res = service.sync(GYM, new OfflineSyncRequest(List.of(item("c1", "token-1"), item("c1", "token-1"))));

        assertThat(res.alreadySynced()).isEqualTo(1);
        assertThat(res.received()).isEqualTo(1);
        verify(accessService, never()).validate(eq(GYM), any());
    }

    @Test
    @DisplayName("un QR invalido se registra como denegado sin abortar el lote")
    void loteConErrorParcial() {
        when(syncRepository.findByClientId(GYM, "c1")).thenReturn(Optional.empty());
        when(qrTokenService.verify("bad-token")).thenThrow(ApiException.badRequest("INVALID_QR", "El codigo QR no es valido."));
        when(accessService.validate(eq(GYM), any(ValidateAccessRequest.class)))
                .thenThrow(ApiException.badRequest("INVALID_QR", "El codigo QR no es valido."))
                .thenReturn(decision(true, "CHECK_IN", 51L));
        when(syncRepository.findByClientId(GYM, "c2")).thenReturn(Optional.empty());
        when(qrTokenService.verify("token-2")).thenReturn(new QrPayload(51L, GYM, 10L, "jti-2", OCCURRED, OCCURRED));

        OfflineSyncResponse res = service.sync(GYM, new OfflineSyncRequest(List.of(item("c1", "bad-token"), item("c2", "token-2"))));

        assertThat(res.allowed()).isEqualTo(1);
        assertThat(res.denied()).isEqualTo(1);
        verify(syncRepository).insert(GYM, "c1", null, null, "DENY", "INVALID_QR");
    }

    @Test
    @DisplayName("rechaza lote vacio")
    void rechazaVacio() {
        assertThatThrownBy(() -> service.sync(GYM, new OfflineSyncRequest(List.of())))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).code()).isEqualTo("EMPTY_OFFLINE_BATCH"));
    }

    private static OfflineAttemptRequest item(String clientId, String token) {
        return new OfflineAttemptRequest(clientId, token, "tablet-1", OCCURRED);
    }

    private static AccessDecision decision(boolean allowed, String reason, Long userId) {
        return new AccessDecision(allowed, allowed ? "ALLOW" : "DENY", reason, "Mensaje",
                userId, "Ana", "ACTIVE", allowed ? "CHECK_IN" : null, OCCURRED, null);
    }
}
