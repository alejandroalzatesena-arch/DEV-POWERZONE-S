package app.powerzone.classes;

import app.powerzone.classes.dto.BookingResponse;
import app.powerzone.common.SecurityUtils;
import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ClassBookingController {

    private final ClassBookingService service;

    public ClassBookingController(ClassBookingService service) {
        this.service = service;
    }

    @PostMapping("/classes/sessions/{sessionId}/bookings")
    public ResponseEntity<BookingResponse> book(@PathVariable long sessionId) {
        BookingResponse created = service.book(SecurityUtils.currentGymId(), sessionId, SecurityUtils.currentUserId(), SecurityUtils.isStaff());
        return ResponseEntity.status(201).body(created);
    }

    @DeleteMapping("/classes/sessions/{sessionId}/bookings/me")
    public BookingResponse cancelMine(@PathVariable long sessionId) {
        return service.cancel(SecurityUtils.currentGymId(), sessionId, SecurityUtils.currentUserId(), SecurityUtils.isStaff());
    }

    @GetMapping("/me/class-bookings")
    public List<BookingResponse> mine(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return service.myBookings(SecurityUtils.currentGymId(), SecurityUtils.currentUserId(), from, to);
    }
}

