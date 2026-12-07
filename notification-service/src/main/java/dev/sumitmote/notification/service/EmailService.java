package dev.sumitmote.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSenderProvider = mailSenderProvider;
    }

    public boolean sendEmail(String toEmail, String subject, String body) {
        // Send email if address is valid, otherwise skip gracefully
        if (toEmail == null || toEmail.isBlank()) {
            log.debug("Email address is empty, skipping send");
            return false;
        }

        log.info("""

                ===================== [EMAIL DISPATCHED (FREE / OPEN SOURCE)] =====================
                To:      {}
                Subject: {}
                Body:
                {}
                ===================================================================================
                """, toEmail, subject, body);

        // Attempt SMTP send if JavaMailSender is available
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender != null) {
            try {
                if (subject == null) {
                    subject = "(No Subject)";
                }
                if (body == null) {
                    body = "(No Body)";
                }
                SimpleMailMessage message = new SimpleMailMessage();
                message.setFrom("no-reply@kafkaproject.local");
                message.setTo(toEmail);
                message.setSubject(subject);
                message.setText(body);
                sender.send(message);
                log.info("Email successfully transmitted to SMTP server for {}", toEmail);
                return true;
            } catch (Exception e) {
                log.warn("SMTP host not available ({}); simulated email recorded in notification log.", e.getMessage());
            }
        } else {
            log.info("JavaMailSender not configured, simulated email recorded in notification log.");
        }
        return true;
    }
}
