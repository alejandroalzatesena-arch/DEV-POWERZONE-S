package app.powerzone.access;

import app.powerzone.access.dto.AccessDecision;
import app.powerzone.access.dto.OfflineAttemptRequest;
import app.powerzone.access.dto.OfflineSyncItemResponse;
import app.powerzone.access.dto.OfflineSyncRequest;
import app.powerzone.access.dto.OfflineSyncResponse;
import app.powerzone.access.dto.ValidateAccessRequest;
import app.powerzone.common.ApiException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sincroniza los intentos de acceso capturados sin conexion.
 *
 * <p>Cada intento se procesa en su propia transaccion: un QR invalido o
 * expirado se registra como DENY y no aborta el resto del lote. El client_id
 * generado por el dispositivo garantiza idempotencia ante reintentos.</p>
 */
@Service
public class OfflineAccessSyncService {

    private static final int MAX_BATCH = 100;

    private final AccessService accessService;
    private final QrTokenService qrTokenService;
    private final AccessAttemptRepository attemptRepository;
    private final OfflineAccessSyncRepository syncRepository;
    private final TransactionTemplate txTemplate;

    public OfflineAccessSyncService(AccessService accessService,
                                    QrTokenService qrTokenService,
                                    AccessAttemptRepository attemptRepository,
                                    OfflineAccessSyncRepository syncRepository,
                                    PlatformTransactionManager transactionManager) {
        this.accessService = accessService;
        this.qrTokenService = qrTokenService;
        this.attemptRepository = attemptRepository;
        this.syncRepository = syncRepository;
        this.txTemplate = new TransactionTemplate(transactionManager);
        this.txTemplate.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
    }

    public OfflineSyncResponse sync(long gymId, OfflineSyncRequest request) {
        if (request == null || request.attempts() == null || request.attempts().isEmpty()) {
            throw ApiException.badRequest("EMPTY_OFFLINE_BATCH", "No hay intentos offline para sincronizar.");
        }
        if (request.attempts().size() > MAX_BATCH) {
            throw ApiException.badRequest("OFFLINE_BATCH_TOO_LARGE", "El lote no puede superar " + MAX_BATCH + " intentos.");
        }
        Set<String> seen = new HashSet<>();
        List<OfflineSyncItemResponse> items = new ArrayList<>();
        for (OfflineAttemptRequest attempt : request.attempts()) {
            String clientId = attempt.clientId() == null ? "" : attempt.clientId().trim();
            if (clientId.isEmpty() || clientId.length() > 64) {
                throw ApiException.badRequest("INVALID_CLIENT_ID", "Identificador de intento offline invalido.");
            }
            if (!seen.add(clientId)) {
                continue;
            }
            items.add(txTemplate.execute(status -> process(gymId, attempt, clientId)));
        }
        int allowed = (int) items.stream().filter(i -> i.allowed() && !i.alreadySynced()).count();
        int denied = (int) items.stream().filter(i -> !i.allowed() && !i.alreadySynced()).count();
        int already = (int) items.stream().filter(OfflineSyncItemResponse::alreadySynced).count();
        return new OfflineSyncResponse(items.size(), allowed, denied, already, items);
    }

    private OfflineSyncItemResponse process(long gymId, OfflineAttemptRequest request, String clientId) {
        var existing = syncRepository.findByClientId(gymId, clientId);
        if (existing.isPresent()) {
            return new OfflineSyncItemResponse(clientId, "ALLOW".equals(existing.get().result()),
                    existing.get().result(), existing.get().reason(),
                    "Intento ya sincronizado anteriormente.", null, true);
        }

        String jti = null;
        try {
            jti = qrTokenService.verify(request.token()).jti();
        } catch (ApiException ignored) {
            // La decision de denegacion la registra AccessService.validate.
        }
        Instant occurredAt = request.occurredAt();
        try {
            AccessDecision decision = accessService.validate(
                    gymId, new ValidateAccessRequest(request.token(), request.deviceCode()));
            String result = decision.allowed() ? "ALLOW" : "DENY";
            syncRepository.insert(gymId, clientId, decision.userId(), jti, result, decision.reason());
            attemptRepository.markOffline(gymId, jti, occurredAt);
            return new OfflineSyncItemResponse(clientId, decision.allowed(), result, decision.reason(),
                    decision.message(), decision.memberName(), false);
        } catch (ApiException ex) {
            syncRepository.insert(gymId, clientId, null, jti, "DENY", ex.code());
            attemptRepository.markOffline(gymId, jti, occurredAt);
            return new OfflineSyncItemResponse(clientId, false, "DENY", ex.code(),
                    ex.getMessage(), null, false);
        }
    }
}
