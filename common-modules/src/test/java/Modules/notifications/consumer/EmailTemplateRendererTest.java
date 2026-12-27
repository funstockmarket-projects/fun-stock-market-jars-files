package Modules.notifications.consumer;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EmailTemplateRendererTest {

    private final EmailTemplateRenderer renderer = new EmailTemplateRenderer();

    @Test
    void fillsValuesFromDataAndEscapesHtml() {
        EmailTemplate template = template("Trade {{symbol}}", "<p>Hello {{name}}</p>", List.of("symbol", "name"));

        EmailTemplateRenderer.RenderedEmail result = renderer.render(template,
                Map.of("symbol", "TCS", "name", "<Asha & Co>"));

        assertEquals("Trade TCS", result.getSubject());
        assertEquals("<p>Hello &lt;Asha &amp; Co&gt;</p>", result.getHtmlBody());
    }

    @Test
    void removesLineBreaksFromSubjectValues() {
        EmailTemplate template = template("Hello {{name}}", "<p>{{name}}</p>", List.of("name"));

        EmailTemplateRenderer.RenderedEmail result = renderer.render(template,
                Map.of("name", "Asha\r\nB"));

        assertEquals("Hello AshaB", result.getSubject());
    }

    @Test
    void rejectsMissingRequiredValues() {
        EmailTemplate template = template("Hello {{name}}", "<p>{{name}}</p>", List.of("name"));

        NotificationProcessingException exception = assertThrows(NotificationProcessingException.class,
                () -> renderer.render(template, Map.of()));

        assertEquals("required_value_missing", exception.getOutcome());
    }

    @Test
    void rejectsUnresolvedPlaceholdersEvenWhenNotRequired() {
        EmailTemplate template = template("Hello", "<p>{{optionalValue}}</p>", List.of());

        NotificationProcessingException exception = assertThrows(NotificationProcessingException.class,
                () -> renderer.render(template, Map.of()));

        assertEquals("placeholder_value_missing", exception.getOutcome());
    }

    @Test
    void rejectsInactiveTemplates() {
        EmailTemplate template = template("Hello", "<p>Body</p>", List.of());
        template.setActive(false);

        NotificationProcessingException exception = assertThrows(NotificationProcessingException.class,
                () -> renderer.render(template, Map.of()));

        assertEquals("template_inactive", exception.getOutcome());
    }

    private EmailTemplate template(String subject, String body, List<String> required) {
        EmailTemplate template = new EmailTemplate();
        template.setTemplateType("TRADE_ORDER");
        template.setSubject(subject);
        template.setHtmlBody(body);
        template.setRequiredPlaceholders(required);
        template.setActive(true);
        return template;
    }
}
