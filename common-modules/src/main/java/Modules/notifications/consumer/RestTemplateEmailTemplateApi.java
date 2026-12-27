package Modules.notifications.consumer;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class RestTemplateEmailTemplateApi implements EmailTemplateApi {

    private final RestTemplate restTemplate;
    private final URI baseUri;
    private final String username;
    private final String password;

    public RestTemplateEmailTemplateApi(RestTemplate restTemplate, String baseUrl,
                                        String username, String password) {
        this.restTemplate = restTemplate;
        this.baseUri = validateBaseUri(baseUrl);
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Template API credentials must be configured");
        }
        this.username = username;
        this.password = password;
    }

    @Override
    public EmailTemplate getTemplate(String templateType) {
        URI uri = URI.create(stripTrailingSlash(baseUri.toString())
                + "/api/email-templates/type/" + templateType);
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth(username, password, StandardCharsets.UTF_8);
        ResponseEntity<EmailTemplate> response = restTemplate.exchange(
                uri, HttpMethod.GET, new HttpEntity<>(headers), EmailTemplate.class);
        return response.getBody();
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
                throw new IllegalArgumentException("Template API must use HTTPS (HTTP is limited to localhost)");
            }
            return uri;
        } catch (URISyntaxException exception) {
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
