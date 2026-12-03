package com.cadence.app.auth;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
@Service
public class MailDeliveryService {
    private static final Logger log=LoggerFactory.getLogger(MailDeliveryService.class);
    private final ObjectProvider<JavaMailSender> sender;
    private final Environment environment;
    @Value("${app.mail.enabled:false}") private boolean enabled;
    @Value("${app.mail.from:no-reply@example.invalid}") private String from;
    public MailDeliveryService(ObjectProvider<JavaMailSender> sender, Environment environment){this.sender=sender;this.environment=environment;}
    public void send(String to, String subject, String body, String purpose) {
        if (enabled) {
            JavaMailSender mail=sender.getIfAvailable();
            if(mail==null) throw new IllegalStateException("Mail is enabled but no SMTP sender is configured");
            SimpleMailMessage message=new SimpleMailMessage(); message.setFrom(from); message.setTo(to); message.setSubject(subject); message.setText(body); mail.send(message);
            log.info("Mail delivered purpose={} recipientHash={}",purpose, Integer.toHexString(to.toLowerCase().hashCode()));
            return;
        }
        boolean local=java.util.Arrays.asList(environment.getActiveProfiles()).contains("local");
        if(local) log.warn("LOCAL DEVELOPMENT MAIL (not delivered) to={} purpose={} subject={} body={}",to,purpose,subject,body);
        else throw new IllegalStateException("Email delivery is not configured. Set MAIL_ENABLED and SMTP settings before production registration.");
    }
}
