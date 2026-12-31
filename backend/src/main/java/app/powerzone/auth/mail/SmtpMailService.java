package app.powerzone.auth.mail;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Adaptador SMTP opcional; se activa solo con powerzone.notifications.smtp-enabled=true. */
@Service
@ConditionalOnProperty(name = "powerzone.notifications.smtp-enabled", havingValue = "true")
public class SmtpMailService implements MailService {

    private final JavaMailSender sender;
    private final String from;

    public SmtpMailService(JavaMailSender sender,
                           @Value("${spring.mail.username:no-reply@powerzone.app}") String from) {
        this.sender = sender;
        this.from = from;
    }

    @Override
    public void sendRegistrationConfirmation(String to, String firstName) {
        send(to, "Bienvenido a PowerZone, " + firstName,
                "Tu cuenta ha sido creada. Ya puedes acceder a la plataforma.");
    }

    @Override
    public void sendPasswordReset(String to, String firstName, String resetUrl) {
        send(to, "Recuperacion de contrasena",
                "Hola " + firstName + ", utiliza este enlace para restablecer tu contrasena: " + resetUrl);
    }

    @Override
    public void sendNotification(String to, String title, String body, String link) {
        send(to, title, body + (link == null ? "" : "\n\n" + link));
    }

    private void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        sender.send(message);
    }
}
