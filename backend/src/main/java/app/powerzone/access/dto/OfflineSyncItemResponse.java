package app.powerzone.access.dto;

public record OfflineSyncItemResponse(
        String clientId,
        boolean allowed,
        String result,
        String reason,
        String message,
        String memberName,
        boolean alreadySynced) {
}
