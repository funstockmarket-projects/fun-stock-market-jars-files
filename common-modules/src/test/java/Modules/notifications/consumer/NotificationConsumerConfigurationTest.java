package Modules.notifications.consumer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationConsumerConfigurationTest {

    @Test
    void consumerConfigurationIsDisabledByDefault() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(NotificationConsumerConfiguration.class);
            context.refresh();

            assertFalse(context.containsBean("emailNotificationConsumer"));
            assertTrue(context.getBeansOfType(ConnectionFactory.class).isEmpty());
        }
    }

    @Test
    void consumerConfigurationCanBeExplicitlyDisabled() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(
                    new MapPropertySource("test", Map.of("funmarket.notification.consumer.enabled", "false")));
            context.register(NotificationConsumerConfiguration.class);
            context.refresh();

            assertFalse(context.containsBean("emailNotificationConsumer"));
            assertTrue(context.getBeansOfType(ConnectionFactory.class).isEmpty());
        }
    }
}
