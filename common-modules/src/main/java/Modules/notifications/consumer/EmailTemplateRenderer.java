package Modules.notifications.consumer;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EmailTemplateRenderer {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([A-Za-z0-9_]+)}}");
    private static final Pattern REQUIRED_NAME = Pattern.compile("[A-Za-z0-9_]+");

    public RenderedEmail render(EmailTemplate template, Map<String, Object> data) {
        if (template == null || !template.isActive()) {
            throw new NotificationProcessingException("template_inactive");
        }
        if (template.getSubject() == null || template.getHtmlBody() == null
                || template.getRequiredPlaceholders() == null || data == null) {
            throw new NotificationProcessingException("template_invalid");
        }

        List<String> required = template.getRequiredPlaceholders();
        for (String name : required) {
            if (name == null || !REQUIRED_NAME.matcher(name).matches()) {
                throw new NotificationProcessingException("template_invalid");
            }
            if (!data.containsKey(name) || data.get(name) == null) {
                throw new NotificationProcessingException("required_value_missing");
            }
        }

        String subject = substitute(template.getSubject(), data, false);
        String htmlBody = substitute(template.getHtmlBody(), data, true);
        subject = subject.replace("\r", "").replace("\n", "");
        rejectUnresolvedPlaceholders(subject);
        rejectUnresolvedPlaceholders(htmlBody);
        return new RenderedEmail(subject, htmlBody);
    }

    private String substitute(String source, Map<String, Object> data, boolean escapeHtml) {
        Matcher matcher = PLACEHOLDER.matcher(source);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String name = matcher.group(1);
            Object value = data.get(name);
            if (value == null) {
                throw new NotificationProcessingException("placeholder_value_missing");
            }
            String replacement = String.valueOf(value);
            if (escapeHtml) {
                replacement = escapeHtml(replacement);
            } else {
                replacement = replacement.replace("\r", "").replace("\n", "");
            }
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private void rejectUnresolvedPlaceholders(String value) {
        if (PLACEHOLDER.matcher(value).find() || value.contains("{{") || value.contains("}}")) {
            throw new NotificationProcessingException("unresolved_placeholder");
        }
    }

    public static final class RenderedEmail {
        private final String subject;
        private final String htmlBody;

        public RenderedEmail(String subject, String htmlBody) {
            this.subject = subject;
            this.htmlBody = htmlBody;
        }

        public String getSubject() {
            return subject;
        }

        public String getHtmlBody() {
            return htmlBody;
        }
    }
}
