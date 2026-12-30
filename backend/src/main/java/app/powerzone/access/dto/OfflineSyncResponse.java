package app.powerzone.access.dto;

import java.util.List;

public record OfflineSyncResponse(
        int received,
        int allowed,
        int denied,
        int alreadySynced,
        List<OfflineSyncItemResponse> items) {
}
