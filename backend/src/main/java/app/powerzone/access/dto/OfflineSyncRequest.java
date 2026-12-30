package app.powerzone.access.dto;

import jakarta.validation.Valid;
import java.util.List;

public record OfflineSyncRequest(@Valid List<OfflineAttemptRequest> attempts) {
}
