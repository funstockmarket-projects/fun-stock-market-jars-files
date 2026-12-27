package Modules.notifications.messagingServices;

import Modules.notifications.DTO.MessagePayload;
import Modules.notifications.DTO.NotificationType;
import Modules.notifications.NotificationsStatusCodes;
import jakarta.mail.Multipart;
import jakarta.mail.MessagingException;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.net.SocketTimeoutException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailNotificationTest {

    @Test
    void existingNotificationApiSendsHtmlRegistrationMessageWithCleanTextFallback() throws Exception {
        RecordingMailSender sender = new RecordingMailSender();
        EmailNotification emailNotification = new EmailNotification(sender);
        Notification notification = new Notification(new NotificationFactory(List.of(emailNotification)));
        MessagePayload registrationPayload = MessagePayload.builder()
                .subject("Welcome")
                .from("no-reply@example.com")
                .to("user@example.com")
                .notificationBody("<html><head><title>Template title</title></head>"
                        + "<body><style>body{color:red}</style><p>Registration complete</p></body></html>")
                .isHTML(true)
                .build();
        assertTrue(registrationPayload.isHTML());

        NotificationsStatusCodes result = notification.sendNotification(
                registrationPayload,
                NotificationType.EMAIL);

        assertEquals(NotificationsStatusCodes.SEND, result);
        assertEquals(1, sender.sendCalls);
        assertEquals(null, sender.message.getHeader("Precedence"));
        String html = collectContent(sender.message, "text/html");
        String plainText = collectContent(sender.message, "text/plain");
        assertTrue(html.contains("<p>Registration complete</p>"), "HTML part: " + html
                + "; message type: " + sender.message.getContentType());
        assertTrue(plainText.contains("Registration complete"));
        assertFalse(plainText.contains("Template title"));
        assertFalse(plainText.contains("body{color:red}"));
        assertFalse(plainText.contains("Invalid Date"));
    }

    @Test
    void retriesTemporaryMailFailureOnlyOnce() {
        RecordingMailSender sender = new RecordingMailSender();
        sender.failTemporarilyOnce = true;
        EmailNotification emailNotification = new EmailNotification(sender);

        emailNotification.sendNotification(MessagePayload.builder()
                .from("no-reply@example.com")
                .to("user@example.com")
                .notificationBody("Registration complete")
                .build());

        assertEquals(2, sender.sendCalls);
    }

    @Test
    void doesNotRetryAuthenticationFailure() {
        RecordingMailSender sender = new RecordingMailSender();
        sender.authenticationFailure = true;
        EmailNotification emailNotification = new EmailNotification(sender);

        try {
            emailNotification.sendNotification(MessagePayload.builder()
                    .from("no-reply@example.com")
                    .to("user@example.com")
                    .notificationBody("Registration complete")
                    .build());
        } catch (RuntimeException expected) {
            assertEquals(1, sender.sendCalls);
            return;
        }
        throw new AssertionError("Expected authentication failure");
    }

    private String collectContent(Part part, String contentType) throws Exception {
        if (part.isMimeType(contentType)) {
            return part.getContent().toString();
        }
        Object content = part.getContent();
        if (content instanceof Multipart) {
            Multipart multipart = (Multipart) content;
            StringBuilder result = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                result.append(collectContent(multipart.getBodyPart(i), contentType));
            }
            return result.toString();
        }
        return "";
    }

    private static class RecordingMailSender extends JavaMailSenderImpl {
        private int sendCalls;
        private MimeMessage message;
        private boolean failTemporarilyOnce;
        private boolean authenticationFailure;

        @Override
        public void send(MimeMessage message) {
            sendCalls++;
            try {
                message.saveChanges();
            } catch (MessagingException exception) {
                throw new MailSendException("Unable to prepare test message", exception);
            }
            this.message = message;
            if (authenticationFailure) {
                throw new MailAuthenticationException("authentication failed");
            }
            if (failTemporarilyOnce && sendCalls == 1) {
                throw new MailSendException("temporary connection failure", new SocketTimeoutException());
            }
        }
    }
}
