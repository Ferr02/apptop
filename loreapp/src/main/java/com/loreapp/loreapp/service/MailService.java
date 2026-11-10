package com.loreapp.loreapp.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * The only class that sends e-mail. If no mail server is configured ({@code spring.mail.host} in
 * secrets.properties) nothing is sent: the message is written to the server log instead, which is what is
 * wanted while developing. To send real e-mails only the configuration has to change.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    @Autowired private ObjectProvider<JavaMailSender> sender;

    @Value("${app.mail.from:no-reply@loreapp.local}")
    private String from;

    public void send(String to, String subject, String text) {
        JavaMailSender mailSender = sender.getIfAvailable();
        if (mailSender == null) {
            log.warn("[MAIL NOT CONFIGURED] Would send to {} | {} | {}", to, subject, text);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
    }
}
