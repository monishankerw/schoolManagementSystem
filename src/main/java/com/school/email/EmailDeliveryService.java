package com.school.email;

import com.school.entity.EmailAttachment;
import com.school.entity.EmailNotification;
import com.school.entity.EmailSettings;
import com.school.entity.enums.MailProvider;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.UnsupportedEncodingException;
import java.util.List;
import java.util.UUID;

/** Builds the MIME message (HTML + text alternative + attachments) and hands it to the configured provider. */
@Service
public class EmailDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryService.class);

    private final MailSenderFactory senderFactory;
    private final AttachmentRenderer attachmentRenderer;
    private final BrevoApiClient brevo;
    private final com.school.tenancy.SchoolDirectory schools;

    public EmailDeliveryService(MailSenderFactory senderFactory, AttachmentRenderer attachmentRenderer,
                                BrevoApiClient brevo, com.school.tenancy.SchoolDirectory schools) {
        this.schools = schools;
        this.brevo = brevo;
        this.senderFactory = senderFactory;
        this.attachmentRenderer = attachmentRenderer;
    }

    /** @return provider message id */
    public String send(EmailSettings settings, EmailNotification n, List<EmailAttachment> attachments)
            throws MessagingException, UnsupportedEncodingException {
        if (settings.getProvider() == MailProvider.LOG) {
            log.info("[LOG provider - not delivered] To: {} | Subject: {} | Attachments: {}\n{}", n.getRecipientEmail(),
                    n.getSubject(), attachments.stream().map(EmailAttachment::getFileName).toList(), n.getTemplateKey().isSecret() ? "(contains a code or link: not logged)" : n.getTextBody());
            return "log-" + UUID.randomUUID();
        }
        String from = StringUtils.hasText(settings.getFromEmail()) ? settings.getFromEmail()
                : senderFactory.defaultFrom(settings.getProvider());
        if (!StringUtils.hasText(from)) {
            throw new IllegalStateException("No sender address: set the From email in Email settings (or MAIL_FROM_EMAIL).");
        }
        // Without a name in the settings, people see the name of their school.
        String fromName = StringUtils.hasText(settings.getFromName()) ? settings.getFromName()
                : schools.byId(n.getSchoolId()).map(com.school.tenancy.SchoolDirectory.Info::name).orElse(from);
        if (senderFactory.usesBrevoApi(settings.getProvider())) {
            List<BrevoApiClient.File> files = attachments.stream()
                    .map(a -> new BrevoApiClient.File(a.getFileName(), attachmentRenderer.render(a))).toList();
            return brevo.send(from, fromName, settings.getReplyTo(), n.getRecipientEmail(),
                    n.getRecipientName(), n.getSubject(), n.getHtmlBody(), n.getTextBody(), n.getEventId(), files);
        }
        JavaMailSenderImpl sender = senderFactory.sender(settings.getProvider());
        MimeMessage message = sender.createMimeMessage();
        boolean multipart = n.getHtmlBody() != null || !attachments.isEmpty();
        MimeMessageHelper helper = new MimeMessageHelper(message, multipart, "UTF-8");
        helper.setFrom(new InternetAddress(from, fromName, "UTF-8"));
        if (StringUtils.hasText(settings.getReplyTo())) {
            helper.setReplyTo(settings.getReplyTo());
        }
        if (StringUtils.hasText(n.getRecipientName())) {
            helper.setTo(new InternetAddress(n.getRecipientEmail(), n.getRecipientName(), "UTF-8"));
        } else {
            helper.setTo(n.getRecipientEmail());
        }
        helper.setSubject(n.getSubject());
        if (n.getHtmlBody() != null) {
            helper.setText(n.getTextBody(), n.getHtmlBody());
        } else {
            helper.setText(n.getTextBody(), false);
        }
        for (EmailAttachment a : attachments) {
            byte[] bytes = attachmentRenderer.render(a);
            helper.addAttachment(a.getFileName(), new ByteArrayResource(bytes), a.getContentType());
        }
        message.setHeader("X-SmartSchool-Event-Id", n.getEventId());
        sender.send(message);
        return message.getMessageID();
    }
}
