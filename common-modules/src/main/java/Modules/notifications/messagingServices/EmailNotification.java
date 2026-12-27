package Modules.notifications.messagingServices;

import Modules.CommonModels.exceptions.FunMarketException;
import Modules.CommonModels.exceptions.ServerExceptions;
import Modules.notifications.DTO.MessagePayload;
import Modules.notifications.DTO.NotificationType;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component(value = "emailNotification")
public class EmailNotification implements NotificationService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Logger log = LoggerFactory.getLogger(EmailNotification.class);

    private final JavaMailSender mailSender;

    @org.springframework.beans.factory.annotation.Value("${spring.mail.from:}")
    private String configuredFromAddress;

    public EmailNotification(JavaMailSender javaMailSender) {
        this.mailSender = javaMailSender;
    }

    @Override
    public void sendNotification(MessagePayload payload) {
        if (payload == null || payload.getTriggerAddress() == null || payload.getTriggerAddress().isEmpty()) {
            throw new FunMarketException("Cannot send email without recipients");
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            message.setHeader("X-Priority", "3");
            message.setHeader("Auto-Submitted", "auto-generated");

            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            String senderAddress = resolveFromAddress(payload);
            helper.setFrom(senderAddress, "FunMarket Notifications");

            if (payload.getFrom() != null && !payload.getFrom().isBlank()
                    && !payload.getFrom().equalsIgnoreCase(senderAddress)) {
                helper.setReplyTo(payload.getFrom());
            }

            helper.setTo(convertToArray(payload.getTriggerAddress()));
            if (payload.getCc() != null && !payload.getCc().isEmpty()) {
                helper.setCc(convertToArray(payload.getCc()));
            }
            if (payload.getBcc() != null && !payload.getBcc().isEmpty()) {
                helper.setBcc(convertToArray(payload.getBcc()));
            }

            String subject = payload.getSubject() == null || payload.getSubject().isBlank()
                    ? "FunMarket Alert" : payload.getSubject();
            helper.setSubject(removeLineBreaks(subject));

            String body = payload.getNotificationBody() == null ? "" : payload.getNotificationBody();
            if (payload.isHTML()) {
                MimeMultipart alternative = new MimeMultipart("alternative");
                MimeBodyPart plainPart = new MimeBodyPart();
                plainPart.setText(stripHtmlToPlainText(body), "UTF-8");
                MimeBodyPart htmlPart = new MimeBodyPart();
                htmlPart.setContent(body, "text/html; charset=UTF-8");
                alternative.addBodyPart(plainPart);
                alternative.addBodyPart(htmlPart);
                message.setContent(alternative);
            } else {
                helper.setText(looksLikeHtml(body) ? stripHtmlToPlainText(body) : body, false);
            }

            sendWithOneTemporaryRetry(message);
            log.info("Email successfully sent [recipients={}]",
                    payload.getTriggerAddress().stream().map(EmailNotification::maskEmail)
                            .collect(Collectors.joining(",")));
        } catch (MessagingException | UnsupportedEncodingException e) {
            log.warn("Failed to construct email [errorType={}]", e.getClass().getSimpleName());
            throw new FunMarketException("Unable to construct email notification");
        } catch (MailException e) {
            throw new FunMarketException("Email delivery failed");
        }
    }

    @Override
    public NotificationType getNotificationType() {
        return NotificationType.EMAIL;
    }

    private void sendWithOneTemporaryRetry(MimeMessage message) {
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                mailSender.send(message);
                return;
            } catch (MailException exception) {
                if (attempt == 0 && isTemporaryMailFailure(exception)) {
                    log.warn("Temporary email transport failure [outcome=retry_once]");
                    continue;
                }
                if (isAuthenticationFailure(exception)) {
                    throw new FunMarketException("Email delivery failed: mail authentication was rejected");
                }
                if (isInvalidAddressFailure(exception)) {
                    throw new FunMarketException("Email delivery failed: recipient address was rejected");
                }
                throw new FunMarketException("Email delivery failed: mail transport error");
            }
        }
    }

    private boolean isTemporaryMailFailure(MailException exception) {
        if (exception instanceof MailAuthenticationException
                || exception instanceof MailParseException
                || exception instanceof MailPreparationException
                || isAuthenticationFailure(exception)
                || isInvalidAddressFailure(exception)) {
            return false;
        }
        if (hasCauseType(exception, SocketTimeoutException.class)
                || hasCauseType(exception, ConnectException.class)
                || hasCauseType(exception, SocketException.class)
                || hasCauseType(exception, UnknownHostException.class)) {
            return true;
        }
        for (Throwable cause : allCauses(exception)) {
            if (cause.getClass().getSimpleName().startsWith("SMTP")
                    && cause.getMessage() != null
                    && Pattern.compile("\\b4\\d\\d\\b").matcher(cause.getMessage()).find()) {
                return true;
            }
        }
        return false;
    }

    private boolean hasCauseType(Throwable exception, Class<?> type) {
        for (Throwable cause : allCauses(exception)) {
            if (type.isInstance(cause)) {
                return true;
            }
        }
        return false;
    }

    private boolean isAuthenticationFailure(Throwable exception) {
        return hasCauseType(exception, MailAuthenticationException.class)
                || hasCauseType(exception, AuthenticationFailedException.class);
    }

    private boolean isInvalidAddressFailure(Throwable exception) {
        return hasCauseType(exception, AddressException.class)
                || hasCauseType(exception, SendFailedException.class);
    }

    private List<Throwable> allCauses(Throwable exception) {
        List<Throwable> pending = new ArrayList<>();
        List<Throwable> causes = new ArrayList<>();
        Map<Throwable, Boolean> visited = new IdentityHashMap<>();
        if (exception != null) {
            pending.add(exception);
        }
        while (!pending.isEmpty()) {
            Throwable current = pending.remove(pending.size() - 1);
            if (visited.put(current, Boolean.TRUE) != null) {
                continue;
            }
            causes.add(current);
            if (current.getCause() != null) {
                pending.add(current.getCause());
            }
            if (current instanceof MessagingException
                    && ((MessagingException) current).getNextException() != null) {
                pending.add(((MessagingException) current).getNextException());
            }
            if (current instanceof MailSendException) {
                Map<Object, Exception> failedMessages = ((MailSendException) current).getFailedMessages();
                if (failedMessages != null) {
                    for (Exception failed : failedMessages.values()) {
                        if (failed != null) {
                            pending.add(failed);
                        }
                    }
                }
            }
        }
        return causes;
    }

    private String[] convertToArray(Set<String> emails) {
        try {
            validateActionAddress(emails);
            return emails.toArray(new String[0]);
        } catch (ServerExceptions e) {
            throw new FunMarketException(e.getMessage());
        }
    }

    private boolean validateActionAddress(Set<String> emails) throws ServerExceptions {
        if (emails == null || emails.isEmpty()) {
            throw new ServerExceptions("Cannot process empty email set");
        }

        List<String> invalidEmails = new ArrayList<>();
        for (String email : emails) {
            if (email == null || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
                log.warn("Invalid email address identified [{}]", maskEmail(email));
                invalidEmails.add(email);
            }
        }

        if (!invalidEmails.isEmpty()) {
            throw new ServerExceptions("Invalid email address in notification payload");
        }
        return true;
    }

    private String resolveFromAddress(MessagePayload payload) {
        if (configuredFromAddress != null && !configuredFromAddress.isBlank()) {
            return configuredFromAddress.trim();
        }
        if (payload.getFrom() != null && !payload.getFrom().isBlank()) {
            return payload.getFrom().trim();
        }
        throw new FunMarketException("No valid sender email configured for outbound mail");
    }

    private String stripHtmlToPlainText(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return html.replaceAll("(?is)<(head|style|script|title)\\b[^>]*>.*?</\\1>", "")
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</p\\s*>", "\n\n")
                .replaceAll("(?i)</li\\s*>", "\n")
                .replaceAll("<[^>]*>", "")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .trim();
    }

    private boolean looksLikeHtml(String body) {
        return body.matches("(?is).*<(?:/?[a-z][^>]*|![^>]*)>.*");
    }

    private String removeLineBreaks(String value) {
        return value.replace("\r", "").replace("\n", "");
    }

    private static String maskEmail(String address) {
        if (address == null || address.isBlank()) {
            return "invalid";
        }
        int at = address.indexOf('@');
        if (at <= 0 || at == address.length() - 1) {
            return "invalid";
        }
        String domain = address.substring(at + 1);
        int dot = domain.lastIndexOf('.');
        String maskedDomain = dot > 0
                ? maskPart(domain.substring(0, dot)) + domain.substring(dot)
                : maskPart(domain);
        return maskPart(address.substring(0, at)) + "@" + maskedDomain;
    }

    private static String maskPart(String value) {
        return value.isEmpty() ? "*" : value.substring(0, 1) + "***";
    }
}
