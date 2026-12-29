package Modules.notifications.consumer;

import io.github.resilience4j.retry.Retry;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public class EmailTemplateService {

    private static final Logger log = LoggerFactory.getLogger(EmailTemplateService.class);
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
            log.info("Template cache hit [templateType={}, outcome=cache_hit]", templateType);
            return cached.template;
        }
        if (cached != null) {
            successfulTemplates.remove(templateType, cached);
            log.info("Template cache expired [templateType={}, outcome=cache_expired]", templateType);
        } else {
            log.debug("Template cache miss [templateType={}, outcome=cache_miss]", templateType);
        }

        try {
            log.info("Template API fetch started [templateType={} ]", templateType);
            EmailTemplate template = apiRetry.executeCallable(() -> templateApi.getTemplate(templateType));
            if (template == null) {
                log.warn("Template API returned null [templateType={}, outcome=template_invalid]", templateType);
                throw new NotificationProcessingException("template_invalid");
            }
            if (template.getTemplateType() == null || !templateType.equals(template.getTemplateType())) {
                log.warn("Template response type mismatch [requested={}, returned={}, outcome=template_invalid]",
                        templateType, template.getTemplateType());
                throw new NotificationProcessingException("template_invalid");
            }
            if (!template.isActive()) {
                log.warn("Template is inactive [templateType={}, outcome=template_inactive]", templateType);
                throw new NotificationProcessingException("template_inactive");
            }
            if (cacheTtl != null && !cacheTtl.isNegative() && !cacheTtl.isZero()) {
                long expiresAt = System.nanoTime() + cacheTtl.toNanos();
                successfulTemplates.put(templateType, new CachedTemplate(template, expiresAt));
                log.debug("Template cached [templateType={}, ttlSeconds={} ]",
                        templateType, cacheTtl.getSeconds());
            }
            log.info("Template API fetch completed [templateType={}, outcome=valid_active_template]", templateType);
            return template;
        } catch (NotificationProcessingException exception) {
            throw exception;
        } catch (HttpClientErrorException exception) {
            int status = exception.getStatusCode().value();
            log.warn("Template API 4xx failure [templateType={}, status={}, responseMessage={}]",
                    templateType, status, exception.getStatusText(), exception);
            if (status == 429) {
                throw new NotificationProcessingException("template_api_unavailable");
            }
            throw mapClientFailure(status);
        } catch (HttpServerErrorException | ResourceAccessException exception) {
            log.error("Template API server/access failure [templateType={}, errorType={}, errorMessage={}]",
                    templateType, exception.getClass().getSimpleName(), exception.getMessage(), exception);
            throw new NotificationProcessingException("template_api_unavailable");
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            log.warn("Template API response failure [templateType={}, status={}, responseMessage={}]",
                    templateType, status, exception.getStatusText(), exception);
            if (status == 429 || status >= 500) {
                throw new NotificationProcessingException("template_api_unavailable");
            }
            throw mapClientFailure(status);
        } catch (Exception exception) {
            log.error("Template API unexpected failure [templateType={}, errorType={}, errorMessage={}]",
                    templateType, exception.getClass().getSimpleName(), exception.getMessage(), exception);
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

    private record CachedTemplate(EmailTemplate template, long expiresAtNanos) {
    }
}
