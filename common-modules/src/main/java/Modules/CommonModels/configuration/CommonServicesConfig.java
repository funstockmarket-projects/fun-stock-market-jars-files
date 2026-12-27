package Modules.CommonModels.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.web.client.RestTemplate;

import java.util.Properties;

@Configuration
public class CommonServicesConfig {

    @Value("${spring.mail.host:smtp.gmail.com}")
    private String mailHost;

    @Value("${spring.mail.port:587}")
    private int mailPort;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${spring.mail.from:}")
    private String mailFrom;

    @Value("${spring.mail.properties.mail.smtp.auth:true}")
    private boolean smtpAuth;

    @Value("${spring.mail.properties.mail.smtp.starttls.enable:true}")
    private boolean smtpStartTlsEnabled;

    @Value("${spring.mail.properties.mail.smtp.connectiontimeout:5000}")
    private int smtpConnectionTimeout;

    @Value("${spring.mail.properties.mail.smtp.timeout:5000}")
    private int smtpTimeout;

    @Value("${spring.mail.properties.mail.smtp.writetimeout:5000}")
    private int smtpWriteTimeout;

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    @Bean
    public JavaMailSender javaMailSender() {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(mailHost);
        mailSender.setPort(mailPort);
        if (mailUsername != null && !mailUsername.isBlank()) {
            mailSender.setUsername(mailUsername);
        }
        if (mailPassword != null && !mailPassword.isBlank()) {
            mailSender.setPassword(mailPassword);
        }
        mailSender.setDefaultEncoding("UTF-8");

        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", smtpAuth);
        props.put("mail.smtp.starttls.enable", smtpStartTlsEnabled);
        props.put("mail.smtp.starttls.required", smtpStartTlsEnabled);
        props.put("mail.smtp.connectiontimeout", smtpConnectionTimeout);
        props.put("mail.smtp.timeout", smtpTimeout);
        props.put("mail.smtp.writetimeout", smtpWriteTimeout);
        props.put("mail.smtp.ssl.trust", mailHost);

        if (mailFrom != null && !mailFrom.isBlank()) {
            props.put("mail.smtp.from", mailFrom);
        }

        if (mailPort == 465) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.starttls.enable", "false");
            props.put("mail.smtp.starttls.required", "false");
        }

        return mailSender;
    }
}
