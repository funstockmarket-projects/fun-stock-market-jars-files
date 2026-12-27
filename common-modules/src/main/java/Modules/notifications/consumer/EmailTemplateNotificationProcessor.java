package Modules.notifications.consumer;

import Modules.notifications.DTO.MessagePayload;
import Modules.notifications.messagingServices.EmailNotification;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public class EmailTemplateNotificationProcessor {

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
        validate(message);
        String messageId = UUID.fromString(message.getMessageId()).toString();
        if (!recentSentMessageCache.claim(messageId)) {
            return "duplicate_skipped";
        }

        try {
            EmailTemplate template = templateService.getTemplate(message.getTemplateType());
            EmailTemplateRenderer.RenderedEmail rendered = renderer.render(template, message.getData());
            var payload = MessagePayload.builder()
                    .subject(rendered.getSubject())
                    .notificationBody(rendered.getHtmlBody())
                    .isHTML(true);
            for (String recipient : message.getRecipients()) {
                payload.to(recipient);
            }
            emailNotification.sendNotification(payload.build());
            recentSentMessageCache.markSent(messageId);
            return "sent";
        } catch (NotificationProcessingException exception) {
            recentSentMessageCache.release(messageId);
            throw exception;
        } catch (RuntimeException exception) {
            recentSentMessageCache.release(messageId);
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
