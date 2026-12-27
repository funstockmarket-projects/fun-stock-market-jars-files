package Modules.notifications.consumer;

import io.github.resilience4j.retry.Retry;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class EmailTemplateService {

    private static final Pattern TEMPLATE_TYPE = Pattern.compile("^[A-Z][A-Z0-9_]{2,49}$");

    private final EmailTemplateApi templateApi;
    private final Retry apiRetry;
    private final Duration cacheTtl;
    private final ConcurrentHashMap<String, CachedTemplate> successfulTemplates = new ConcurrentHashMap<>();

    public EmailTemplateService(EmailTemplateApi templateApi, Retry apiRetry, Duration cacheTtl) {
        this.templateApi = templateApi;
        this.apiRetry = apiRetry;
        this.cacheTtl = cacheTtl;
    }

    public EmailTemplate getTemplate(String templateType) {
        if (templateType == null || !TEMPLATE_TYPE.matcher(templateType).matches()) {
            throw new NotificationProcessingException("invalid_template_type");
        }

        long now = System.nanoTime();
        CachedTemplate cached = successfulTemplates.get(templateType);
        if (cached != null && cached.expiresAtNanos > now) {
            return cached.template;
        }
        if (cached != null) {
            successfulTemplates.remove(templateType, cached);
        }

        try {
            EmailTemplate template = apiRetry.executeCallable(() -> templateApi.getTemplate(templateType));
            if (template == null) {
                throw new NotificationProcessingException("template_invalid");
            }
            if (template.getTemplateType() == null || !templateType.equals(template.getTemplateType())) {
                throw new NotificationProcessingException("template_invalid");
            }
            if (!template.isActive()) {
                throw new NotificationProcessingException("template_inactive");
            }
            if (cacheTtl != null && !cacheTtl.isNegative() && !cacheTtl.isZero()) {
                long expiresAt = System.nanoTime() + cacheTtl.toNanos();
                successfulTemplates.put(templateType, new CachedTemplate(template, expiresAt));
            }
            return template;
        } catch (NotificationProcessingException exception) {
            throw exception;
        } catch (HttpClientErrorException exception) {
            if (exception.getStatusCode().value() == 429) {
                throw new NotificationProcessingException("template_api_unavailable");
            }
            throw mapClientFailure(exception.getStatusCode().value());
        } catch (HttpServerErrorException | ResourceAccessException exception) {
            throw new NotificationProcessingException("template_api_unavailable");
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 429 || status >= 500) {
                throw new NotificationProcessingException("template_api_unavailable");
            }
            throw mapClientFailure(status);
        } catch (Exception exception) {
            throw new NotificationProcessingException("template_api_failure");
        }
    }

    private NotificationProcessingException mapClientFailure(int status) {
        if (status == 404) {
            return new NotificationProcessingException("template_not_found");
        }
        if (status == 401) {
            return new NotificationProcessingException("template_api_unauthorized");
        }
        if (status == 403) {
            return new NotificationProcessingException("template_api_forbidden");
        }
        return new NotificationProcessingException("template_api_rejected");
    }

    private static final class CachedTemplate {
        private final EmailTemplate template;
        private final long expiresAtNanos;

        private CachedTemplate(EmailTemplate template, long expiresAtNanos) {
            this.template = template;
            this.expiresAtNanos = expiresAtNanos;
        }
    }
}
