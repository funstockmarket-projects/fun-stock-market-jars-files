package Modules.notifications.consumer;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.HttpStatusCodeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class RestTemplateEmailTemplateApi implements EmailTemplateApi {

    private static final Logger log = LoggerFactory.getLogger(RestTemplateEmailTemplateApi.class);
    private final RestTemplate restTemplate;
    private final URI baseUri;
    private final String username;
    private final String password;

    public RestTemplateEmailTemplateApi(RestTemplate restTemplate, String baseUrl,
                                        String username, String password) {
        this.restTemplate = restTemplate;
        this.baseUri = validateBaseUri(baseUrl);
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            log.error("Template API credentials are missing [outcome=configuration_error]");
            throw new IllegalArgumentException("Template API credentials must be configured");
        }
        this.username = username;
        this.password = password;
        log.info("Template API credentials configured [usernamePresent={}, passwordPresent={}, outcome=configured]",
                !username.isBlank(), !password.isBlank());
    }

    @Override
    public EmailTemplate getTemplate(String templateType) {
        URI uri = URI.create(stripTrailingSlash(baseUri.toString())
                + "/api/email-templates/type/" + templateType);
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth(username, password, StandardCharsets.UTF_8);
        headers.set(HttpHeaders.ACCEPT, "application/json");
        log.debug("Template API HTTP request started [templateType={}, uri={} ]", templateType, uri);
        try {
            ResponseEntity<EmailTemplate> response = restTemplate.exchange(
                    uri, HttpMethod.GET, new HttpEntity<>(headers), EmailTemplate.class);
            log.info("Template API HTTP response [templateType={}, status={}, bodyPresent={}]",
                    templateType, response.getStatusCode().value(), response.getBody() != null);
            return response.getBody();
        } catch (HttpStatusCodeException exception) {
            log.error("Template API HTTP status failure [templateType={}, uri={}, status={}, responseType={}, responseLength={}, authHeaderSent=true]",
                    templateType, uri, exception.getStatusCode().value(),
                    exception.getResponseHeaders() == null ? null : exception.getResponseHeaders().getFirst(HttpHeaders.CONTENT_TYPE),
                    exception.getResponseBodyAsString().length());
            throw exception;
        } catch (RuntimeException exception) {
            Throwable cause = exception;
            while (cause.getCause() != null && cause.getCause() != cause) {
                cause = cause.getCause();
            }
            log.error("Template API HTTP extraction failure [templateType={}, uri={}, errorType={}, errorMessage={}, rootCauseType={}, rootCauseMessage={}, authHeaderSent=true]",
                    templateType, uri, exception.getClass().getSimpleName(), exception.getMessage(),
                    cause.getClass().getSimpleName(), cause.getMessage(), exception);
            throw exception;
        }
    }

    private static URI validateBaseUri(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            boolean localHttp = "http".equals(scheme)
                    && ("localhost".equals(host) || "127.0.0.1".equals(host)
                    || "::1".equals(host) || "[::1]".equals(host));
            if (!("https".equals(scheme) || localHttp)
                    || host.isBlank() || uri.getUserInfo() != null
                    || uri.getQuery() != null || uri.getFragment() != null) {
                log.error("Template API base URL rejected [scheme={}, host={}, outcome=insecure_or_invalid_url]",
                        scheme, host);
                throw new IllegalArgumentException("Template API must use HTTPS (HTTP is limited to localhost)");
            }
            log.info("Template API configured [scheme={}, host={}, outcome=configured]", scheme, host);
            return uri;
        } catch (URISyntaxException exception) {
            log.error("Template API base URL is malformed [valuePresent={}, errorMessage={}]",
                    value != null, exception.getMessage(), exception);
            throw new IllegalArgumentException("Invalid template API base URL");
        }
    }

    private static String stripTrailingSlash(String value) {
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '/') {
            end--;
        }
        return value.substring(0, end);
    }
}
