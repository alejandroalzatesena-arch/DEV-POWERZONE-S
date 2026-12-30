package app.powerzone.classes.dto;

import app.powerzone.classes.ClassBooking;
import java.time.Instant;

public record BookingResponse(
        long id,
        long sessionId,
        long userId,
        String status,
        String origin,
        Instant bookedAt,
        Instant cancelledAt,
        String className,
        String location,
        Instant startsAt,
        Instant endsAt) {

    public static BookingResponse from(ClassBooking b) {
        return new BookingResponse(b.id(), b.sessionId(), b.userId(), b.status(), b.origin(), b.bookedAt(), b.cancelledAt(),
                b.className(), b.location(), b.startsAt(), b.endsAt());
    }
}
