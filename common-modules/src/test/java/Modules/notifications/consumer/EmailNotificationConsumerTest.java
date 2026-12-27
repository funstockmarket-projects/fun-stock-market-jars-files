package Modules.notifications.consumer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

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
    void jsonContractIgnoresUnknownProducerFields() {
        EmailNotificationMessage message = new ObjectMapper().readValue(
                "{\"messageId\":\"5f2d5a77-1a2b-4c3d-8e9f-001122334455\","
                        + "\"templateType\":\"TRADE_ORDER\",\"recipients\":[\"user@example.com\"],"
                        + "\"data\":{\"symbol\":\"TCS\"},\"futureField\":true}",
                EmailNotificationMessage.class);

        assertEquals("TRADE_ORDER", message.getTemplateType());
        assertEquals("TCS", message.getData().get("symbol"));
    }
}
