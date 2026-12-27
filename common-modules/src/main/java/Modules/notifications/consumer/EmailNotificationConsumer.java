package Modules.notifications.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

public class EmailNotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationConsumer.class);
    private static final Pattern TEMPLATE_TYPE = Pattern.compile("^[A-Z][A-Z0-9_]{2,49}$");
    private static final Pattern UUID_PATTERN =
            Pattern.compile("(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

    private final ObjectMapper objectMapper;
    private final EmailTemplateNotificationProcessor processor;

    public EmailNotificationConsumer(ObjectMapper objectMapper, EmailTemplateNotificationProcessor processor) {
        this.objectMapper = objectMapper;
        this.processor = processor;
    }

    @RabbitListener(queues = "${funmarket.notification.rabbit.queue:notification.queue}",
            containerFactory = "emailNotificationListenerContainerFactory")
    public void receive(Message rawMessage) {
        String body = new String(rawMessage.getBody(), StandardCharsets.UTF_8);
        EmailNotificationMessage message;
        try {
            message = objectMapper.readValue(body, EmailNotificationMessage.class);
        } catch (JacksonException | IllegalArgumentException exception) {
            log.warn("Email notification rejected [messageId=unknown, templateType=unknown, outcome=malformed_json]");
            throw new AmqpRejectAndDontRequeueException("Malformed email notification");
        }
        if (message == null) {
            log.warn("Email notification rejected [messageId=unknown, templateType=unknown, outcome=invalid_message]");
            throw new AmqpRejectAndDontRequeueException("Email notification rejected");
        }

        String messageId = safeMessageId(message.getMessageId());
        String templateType = safeTemplateType(message.getTemplateType());
        try {
            String outcome = processor.process(message);
            log.info("Email notification [messageId={}, templateType={}, outcome={}]",
                    messageId, templateType, outcome);
        } catch (NotificationProcessingException exception) {
            log.warn("Email notification rejected [messageId={}, templateType={}, outcome={}]",
                    messageId, templateType, exception.getOutcome());
            throw new AmqpRejectAndDontRequeueException("Email notification rejected");
        } catch (RuntimeException exception) {
            log.warn("Email notification rejected [messageId={}, templateType={}, outcome=processing_failed]",
                    messageId, templateType);
            throw new AmqpRejectAndDontRequeueException("Email notification rejected");
        }
    }

    private String safeMessageId(String value) {
        if (value == null || !UUID_PATTERN.matcher(value).matches()) {
            return "invalid";
        }
        try {
            return UUID.fromString(value).toString();
        } catch (IllegalArgumentException exception) {
            return "invalid";
        }
    }

    private String safeTemplateType(String value) {
        return value != null && TEMPLATE_TYPE.matcher(value).matches() ? value : "invalid";
    }
}
