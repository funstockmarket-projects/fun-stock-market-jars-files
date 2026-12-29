package Modules.notifications.consumer;

import Modules.notifications.DTO.MessagePayload;
import Modules.notifications.messagingServices.EmailNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public class EmailTemplateNotificationProcessor {

    private static final Logger log = LoggerFactory.getLogger(EmailTemplateNotificationProcessor.class);
    private static final Pattern TEMPLATE_TYPE = Pattern.compile("^[A-Z][A-Z0-9_]{2,49}$");
    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern UUID_PATTERN =
            Pattern.compile("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private final EmailTemplateService templateService;
    private final EmailTemplateRenderer renderer;
    private final EmailNotification emailNotification;
    private final RecentSentMessageCache recentSentMessageCache;

    public EmailTemplateNotificationProcessor(EmailTemplateService templateService,
                                              EmailTemplateRenderer renderer,
                                              EmailNotification emailNotification) {
        this(templateService, renderer, emailNotification, new RecentSentMessageCache());
    }

    EmailTemplateNotificationProcessor(EmailTemplateService templateService,
                                      EmailTemplateRenderer renderer,
                                      EmailNotification emailNotification,
                                      RecentSentMessageCache recentSentMessageCache) {
        this.templateService = templateService;
        this.renderer = renderer;
        this.emailNotification = emailNotification;
        this.recentSentMessageCache = recentSentMessageCache;
    }

    public String process(EmailNotificationMessage message) {
        log.debug("Processor validation started");
        try {
            validate(message);
        } catch (NotificationProcessingException exception) {
            log.warn("Processor validation failed [outcome={}, recipientCount={}]",
                    exception.getOutcome(),
                    message == null || message.getRecipients() == null ? 0 : message.getRecipients().size());
            throw exception;
        }

        String messageId = UUID.fromString(message.getMessageId()).toString();
        log.debug("Processor validation completed [messageId={}, templateType={}, recipientCount={}]",
                messageId, message.getTemplateType(), message.getRecipients().size());

        if (!recentSentMessageCache.claim(messageId)) {
            log.info("Processor duplicate skipped [messageId={}, templateType={} ]",
                    messageId, message.getTemplateType());
            return "duplicate_skipped";
        }
        log.debug("Processor cache claimed [messageId={} ]", messageId);

        try {
            log.info("Processor template lookup started [messageId={}, templateType={} ]",
                    messageId, message.getTemplateType());
            EmailTemplate template = templateService.getTemplate(message.getTemplateType());
            log.debug("Processor template lookup completed [messageId={}, templateType={}, active={} ]",
                    messageId, message.getTemplateType(), template.isActive());

            log.debug("Processor HTML rendering started [messageId={}, templateType={}, dataKeys={} ]",
                    messageId, message.getTemplateType(), message.getData().keySet());
            EmailTemplateRenderer.RenderedEmail rendered = renderer.render(template, message.getData());
            log.debug("Processor HTML rendering completed [messageId={}, htmlLength={}, subjectLength={} ]",
                    messageId, rendered.htmlBody().length(), rendered.subject().length());

            var payload = MessagePayload.builder()
                    .subject(rendered.subject())
                    .notificationBody(rendered.htmlBody())
                    .isHTML(true);
            for (String recipient : message.getRecipients()) {
                payload.to(recipient);
            }

            log.info("Processor email send started [messageId={}, templateType={}, recipientCount={} ]",
                    messageId, message.getTemplateType(), message.getRecipients().size());
            emailNotification.sendNotification(payload.build());
            recentSentMessageCache.markSent(messageId);
            log.info("Processor email send completed [messageId={}, templateType={}, outcome=sent]",
                    messageId, message.getTemplateType());
            return "sent";
        } catch (NotificationProcessingException exception) {
            recentSentMessageCache.release(messageId);
            log.warn("Processor processing failed [messageId={}, templateType={}, outcome={}]",
                    messageId, message.getTemplateType(), exception.getOutcome(), exception);
            throw exception;
        } catch (RuntimeException exception) {
            recentSentMessageCache.release(messageId);
            log.error("Processor unexpected failure [messageId={}, templateType={}, errorType={}, errorMessage={}]",
                    messageId, message.getTemplateType(), exception.getClass().getSimpleName(),
                    exception.getMessage(), exception);
            throw new NotificationProcessingException("email_send_failed");
        }
    }

    private void validate(EmailNotificationMessage message) {
        if (message == null || message.getMessageId() == null
                || !UUID_PATTERN.matcher(message.getMessageId()).matches()) {
            throw new NotificationProcessingException("invalid_message_id");
        }
        try {
            UUID.fromString(message.getMessageId());
        } catch (IllegalArgumentException exception) {
            throw new NotificationProcessingException("invalid_message_id");
        }
        if (message.getTemplateType() == null || !TEMPLATE_TYPE.matcher(message.getTemplateType()).matches()) {
            throw new NotificationProcessingException("invalid_template_type");
        }
        List<String> recipients = message.getRecipients();
        if (recipients == null || recipients.isEmpty()) {
            throw new NotificationProcessingException("invalid_recipients");
        }
        for (String recipient : recipients) {
            if (recipient == null || !EMAIL.matcher(recipient).matches()) {
                throw new NotificationProcessingException("invalid_recipients");
            }
        }
        Map<String, Object> data = message.getData();
        if (data == null) {
            throw new NotificationProcessingException("invalid_message_data");
        }
    }
}
