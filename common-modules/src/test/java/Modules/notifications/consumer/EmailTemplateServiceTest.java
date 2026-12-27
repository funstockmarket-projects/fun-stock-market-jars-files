package Modules.notifications.consumer;

import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailTemplateServiceTest {

    @Test
    void apiRetriesAfterNetworkFailureAndRecovers() {
        AtomicInteger calls = new AtomicInteger();
        EmailTemplateService service = service(type -> {
            if (calls.incrementAndGet() == 1) {
                throw new ResourceAccessException("connection failed");
            }
            return activeTemplate();
        }, retry(3));

        assertEquals(true, service.getTemplate("TRADE_ORDER").isActive());
        assertEquals(2, calls.get());
    }

    @Test
    void exhaustedRetriesFailAfterConfiguredAttempts() {
        AtomicInteger calls = new AtomicInteger();
        EmailTemplateService service = service(type -> {
            calls.incrementAndGet();
            throw new ResourceAccessException("connection failed");
        }, retry(3));

        NotificationProcessingException exception = assertThrows(NotificationProcessingException.class,
                () -> service.getTemplate("TRADE_ORDER"));

        assertEquals("template_api_unavailable", exception.getOutcome());
        assertEquals(3, calls.get());
    }

    @Test
    void unknownTemplateIsNotRetriedOrCached() {
        AtomicInteger calls = new AtomicInteger();
        EmailTemplateService service = service(type -> {
            calls.incrementAndGet();
            throw HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found", null,
                    new byte[0], StandardCharsets.UTF_8);
        }, retry(3));

        NotificationProcessingException exception = assertThrows(NotificationProcessingException.class,
                () -> service.getTemplate("TRADE_ORDER"));

        assertEquals("template_not_found", exception.getOutcome());
        assertEquals(1, calls.get());
    }

    @Test
    void inactiveTemplateIsRejectedAndNotCached() {
        AtomicInteger calls = new AtomicInteger();
        EmailTemplate inactive = activeTemplate();
        inactive.setActive(false);
        EmailTemplateService service = service(type -> {
            calls.incrementAndGet();
            return inactive;
        }, retry(3));

        NotificationProcessingException exception = assertThrows(NotificationProcessingException.class,
                () -> service.getTemplate("TRADE_ORDER"));

        assertEquals("template_inactive", exception.getOutcome());
        assertEquals(1, calls.get());
    }

    private EmailTemplateService service(EmailTemplateApi api, Retry retry) {
        return new EmailTemplateService(api, retry, Duration.ofMinutes(5));
    }

    private Retry retry(int attempts) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(attempts)
                .waitDuration(Duration.ofMillis(1))
                .retryOnException(exception -> exception instanceof ResourceAccessException)
                .build();
        return Retry.of("emailTemplateApiRetryTest", config);
    }

    private EmailTemplate activeTemplate() {
        EmailTemplate template = new EmailTemplate();
        template.setTemplateType("TRADE_ORDER");
        template.setSubject("Trade");
        template.setHtmlBody("<p>Order</p>");
        template.setRequiredPlaceholders(java.util.Collections.emptyList());
        template.setActive(true);
        return template;
    }
}
