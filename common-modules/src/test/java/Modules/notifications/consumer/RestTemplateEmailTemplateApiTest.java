package Modules.notifications.consumer;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RestTemplateEmailTemplateApiTest {

    @Test
    void sendsBasicAuthOnlyOnDedicatedTemplateRequest() {
        CapturingRestTemplate restTemplate = new CapturingRestTemplate();
        RestTemplateEmailTemplateApi api = new RestTemplateEmailTemplateApi(
                restTemplate, "https://templates.example/", "service-user", "secret");

        api.getTemplate("TRADE_ORDER");

        assertEquals(URI.create("https://templates.example/api/email-templates/type/TRADE_ORDER"),
                restTemplate.requestedUri);
        assertEquals("Basic " + Base64.getEncoder().encodeToString(
                        "service-user:secret".getBytes(StandardCharsets.UTF_8)),
                restTemplate.authorization);
    }

    @Test
    void permitsHttpOnlyForLocalhost() {
        new RestTemplateEmailTemplateApi(new CapturingRestTemplate(),
                "http://localhost:8080", "service-user", "secret");

        assertThrows(IllegalArgumentException.class, () -> new RestTemplateEmailTemplateApi(
                new CapturingRestTemplate(), "http://templates.example", "service-user", "secret"));
    }

    private static class CapturingRestTemplate extends RestTemplate {
        private URI requestedUri;
        private String authorization;

        @Override
        @SuppressWarnings("unchecked")
        public <T> ResponseEntity<T> exchange(URI url, HttpMethod method, HttpEntity<?> request,
                                               Class<T> responseType) {
            requestedUri = url;
            authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            return new ResponseEntity<>((T) new EmailTemplate(), HttpStatus.OK);
        }
    }
}
