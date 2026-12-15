package app.powerzone.admin.dto;

public record AdminKpiResponse(
        long activeMembers,
        long newMembers30d,
        long activeRoutines,
        long paymentsCompleted30d,
        long revenueCents30d,
        long expiringMemberships7d) {
}
