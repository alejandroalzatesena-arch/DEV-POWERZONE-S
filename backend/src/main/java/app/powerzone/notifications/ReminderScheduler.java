package app.powerzone.notifications;

import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Barrido periodico e idempotente de recordatorios de reservas pendientes (PPP-175). */
@Component
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final NotificationService service;
    private final Clock clock;

    public ReminderScheduler(NotificationService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${powerzone.notifications.reminder-scan-ms:60000}",
            initialDelayString = "${powerzone.notifications.reminder-scan-ms:60000}")
    public void sendDue() {
        Instant now = clock.instant();
        int sent = service.processDueReminders(now);
        if (sent > 0) {
            log.info("Recordatorios enviados: {}", sent);
        }
    }
}
