package Modules.notifications.consumer;

import Modules.notifications.DTO.MessagePayload;
import Modules.notifications.messagingServices.EmailNotification;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailTemplateNotificationProcessorTest {

    @Test
    void validMessageUsesRenderedTemplateAndDuplicateIsSkipped() {
        AtomicInteger sent = new AtomicInteger();
        AtomicReference<MessagePayload> lastPayload = new AtomicReference<>();
        EmailNotification sender = new EmailNotification(new JavaMailSenderImpl()) {
            @Override
            public void sendNotification(MessagePayload payload) {
                sent.incrementAndGet();
                lastPayload.set(payload);
            }
        };
        EmailTemplateNotificationProcessor processor = processor(type -> template(), sender);

        assertEquals("sent", processor.process(message()));
        assertEquals("duplicate_skipped", processor.process(message()));
        assertEquals(1, sent.get());
        assertEquals("Order for TCS", lastPayload.get().getSubject());
        assertEquals("<p>Order 10 for TCS</p>", lastPayload.get().getNotificationBody());
        assertEquals(true, lastPayload.get().isHTML());
    }

    @Test
    void validatesMessageBeforeRequestingTemplate() {
        AtomicInteger calls = new AtomicInteger();
        EmailTemplateNotificationProcessor processor = processor(type -> {
            calls.incrementAndGet();
            return template();
        }, new EmailNotification(new JavaMailSenderImpl()));
        EmailNotificationMessage message = message();
        message.setTemplateType("bad type");

        NotificationProcessingException exception = assertThrows(NotificationProcessingException.class,
                () -> processor.process(message));

        assertEquals("invalid_template_type", exception.getOutcome());
        assertEquals(0, calls.get());
    }

    private EmailTemplateNotificationProcessor processor(EmailTemplateApi api, EmailNotification sender) {
        Retry retry = Retry.of("processor-test", RetryConfig.custom()
                .maxAttempts(2)
                .waitDuration(Duration.ofMillis(1))
                .retryOnException(exception -> exception instanceof ResourceAccessException)
                .build());
        return new EmailTemplateNotificationProcessor(
                new EmailTemplateService(api, retry, Duration.ofMinutes(5)),
                new EmailTemplateRenderer(), sender);
    }

    private EmailNotificationMessage message() {
        EmailNotificationMessage message = new EmailNotificationMessage();
        message.setMessageId("5f2d5a77-1a2b-4c3d-8e9f-001122334455");
        message.setTemplateType("TRADE_ORDER");
        message.setRecipients(List.of("user@example.com"));
        message.setData(Map.of("symbol", "TCS", "quantity", 10));
        return message;
    }

    private EmailTemplate template() {
        EmailTemplate template = new EmailTemplate();
        template.setTemplateType("TRADE_ORDER");
        template.setSubject("Order for {{symbol}}");
        template.setHtmlBody("<p>Order {{quantity}} for {{symbol}}</p>");
        template.setRequiredPlaceholders(List.of("symbol", "quantity"));
        template.setActive(true);
        return template;
    }
}
