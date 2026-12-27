package Modules.notifications.consumer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EmailNotificationConsumerTest {

    @Test
    void malformedJsonIsRejectedWithoutRequeue() {
        EmailNotificationConsumer consumer = new EmailNotificationConsumer(new ObjectMapper(), null);

        Message message = new Message("{malformed".getBytes(StandardCharsets.UTF_8), new MessageProperties());
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> consumer.receive(message));
    }

    @Test
    void smtpFailureIsRejectedAndReplaySucceeds() {
        ReplayProcessor processor = new ReplayProcessor();
        EmailNotificationConsumer consumer = new EmailNotificationConsumer(new ObjectMapper(), processor);
        Message message = new Message(("{\"messageId\":\"5f2d5a77-1a2b-4c3d-8e9f-001122334455\","
                + "\"templateType\":\"TRADE_ORDER\",\"recipients\":[\"user@example.com\"],"
                + "\"data\":{\"symbol\":\"TCS\"}}")
                .getBytes(StandardCharsets.UTF_8), new MessageProperties());

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> consumer.receive(message));

        consumer.receive(message);
        assertEquals(2, processor.calls.get());
        assertEquals("sent", processor.lastOutcome);
    }

    @Test
    void jsonContractIgnoresUnknownProducerFields() {
        EmailNotificationMessage message = new ObjectMapper().readValue(
                "{\"messageId\":\"5f2d5a77-1a2b-4c3d-8e9f-001122334455\","
                        + "\"templateType\":\"TRADE_ORDER\",\"recipients\":[\"user@example.com\"],"
                        + "\"data\":{\"symbol\":\"TCS\"},\"futureField\":true}",
                EmailNotificationMessage.class);

        assertEquals("TRADE_ORDER", message.getTemplateType());
        assertEquals("TCS", message.getData().get("symbol"));
    }

    private static final class ReplayProcessor extends EmailTemplateNotificationProcessor {
        private final AtomicInteger calls = new AtomicInteger();
        private String lastOutcome;

        private ReplayProcessor() {
            super(null, null, null);
        }

        @Override
        public String process(EmailNotificationMessage message) {
            int attempt = calls.incrementAndGet();
            if (attempt == 1) {
                throw new NotificationProcessingException("email_send_failed");
            }
            lastOutcome = "sent";
            return lastOutcome;
        }
    }
}
