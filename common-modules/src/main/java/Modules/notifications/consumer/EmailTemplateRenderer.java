package Modules.notifications.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EmailTemplateRenderer {

    private static final Logger log = LoggerFactory.getLogger(EmailTemplateRenderer.class);
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([A-Za-z0-9_]+)}}");
    private static final Pattern REQUIRED_NAME = Pattern.compile("[A-Za-z0-9_]+");

    public RenderedEmail render(EmailTemplate template, Map<String, Object> data) {
        log.debug("Template rendering started [templatePresent={}, active={}, dataPresent={}]",
                template != null, template != null && template.isActive(), data != null);
        if (template == null || !template.isActive()) {
            log.warn("Template rendering rejected [outcome=template_inactive]");
            throw new NotificationProcessingException("template_inactive");
        }
        if (template.getSubject() == null || template.getHtmlBody() == null
                || template.getRequiredPlaceholders() == null || data == null) {
            log.warn("Template rendering rejected [templateType={}, outcome=template_invalid, subjectPresent={}, htmlPresent={}, requiredPresent={}, dataPresent={}]",
                    template.getTemplateType(), template.getSubject() != null, template.getHtmlBody() != null,
                    template.getRequiredPlaceholders() != null, data != null);
            throw new NotificationProcessingException("template_invalid");
        }

        List<String> required = template.getRequiredPlaceholders();
        log.debug("Template required placeholders [templateType={}, count={}, names={}]",
                template.getTemplateType(), required.size(), required);
        for (String name : required) {
            if (name == null || !REQUIRED_NAME.matcher(name).matches()) {
                log.warn("Template rendering rejected [templateType={}, invalidPlaceholder={}, outcome=template_invalid]",
                        template.getTemplateType(), name);
                throw new NotificationProcessingException("template_invalid");
            }
            if (!data.containsKey(name) || data.get(name) == null) {
                log.warn("Template rendering rejected [templateType={}, missingPlaceholder={}, outcome=required_value_missing]",
                        template.getTemplateType(), name);
                throw new NotificationProcessingException("required_value_missing");
            }
        }

        String subject = substitute(template.getSubject(), data, false);
        String htmlBody = substitute(template.getHtmlBody(), data, true);
        subject = subject.replace("\r", "").replace("\n", "");
        rejectUnresolvedPlaceholders(subject);
        rejectUnresolvedPlaceholders(htmlBody);
        log.info("Template rendering completed [templateType={}, subjectLength={}, htmlLength={}, outcome=rendered]",
                template.getTemplateType(), subject.length(), htmlBody.length());
        return new RenderedEmail(subject, htmlBody);
    }

    private String substitute(String source, Map<String, Object> data, boolean escapeHtml) {
        Matcher matcher = PLACEHOLDER.matcher(source);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String name = matcher.group(1);
            Object value = data.get(name);
            if (value == null) {
                log.warn("Template placeholder substitution failed [placeholder={}, outcome=placeholder_value_missing]", name);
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
            log.warn("Template rendering rejected [outcome=unresolved_placeholder]");
            throw new NotificationProcessingException("unresolved_placeholder");
        }
    }

    public record RenderedEmail(String subject, String htmlBody) {

    }
}
