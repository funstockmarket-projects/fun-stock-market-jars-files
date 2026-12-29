package Modules.notifications.consumer;

import Modules.notifications.messagingServices.EmailNotification;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.NoSuchAlgorithmException;
import java.security.KeyManagementException;
import java.net.SocketTimeoutException;
import java.time.Duration;

/**
 * Import explicitly in a consuming application; it creates no consumer beans unless enabled.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "funmarket.notification.consumer.enabled", havingValue = "true", matchIfMissing = false)
@EnableRabbit
public class NotificationConsumerConfiguration implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(NotificationConsumerConfiguration.class);
    private CachingConnectionFactory notificationConnectionFactory;

    @Bean
    public EmailTemplateApi emailTemplateApi(
            @Value("${funmarket.notification.template-api.connect-timeout:5s}")
            Duration connectTimeout,
            @Value("${funmarket.notification.template-api.read-timeout:10s}")
            Duration readTimeout,
            @Value("${funmarket.notification.template-api.base-url:}")
            String baseUrl,
            @Value("${funmarket.notification.template-api.username:}")
            String username,
            @Value("${funmarket.notification.template-api.password:}")
            String password) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Math.toIntExact(connectTimeout.toMillis()));
        requestFactory.setReadTimeout(Math.toIntExact(readTimeout.toMillis()));
        RestTemplate dedicatedTemplateRestTemplate = new RestTemplate(requestFactory);
        return new RestTemplateEmailTemplateApi(dedicatedTemplateRestTemplate, baseUrl, username, password);
    }

    @Bean(name = "emailTemplateApiRetry")
    public Retry emailTemplateApiRetry(
            @Value("${resilience4j.retry.instances.emailTemplateApiRetry.maxAttempts:3}")
            int maxAttempts,
            @Value("${resilience4j.retry.instances.emailTemplateApiRetry.waitDuration:5s}")
            Duration waitDuration,
            @Value("${resilience4j.retry.instances.emailTemplateApiRetry.enableExponentialBackoff:true}")
            boolean exponentialBackoff,
            @Value("${resilience4j.retry.instances.emailTemplateApiRetry.exponentialBackoffMultiplier:2}")
            double multiplier) {
        IntervalFunction interval = exponentialBackoff
                ? IntervalFunction.ofExponentialBackoff(waitDuration.toMillis(), multiplier)
                : attempt -> waitDuration.toMillis();
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(maxAttempts)
                .intervalFunction(interval)
                .retryOnException(NotificationConsumerConfiguration::isRetryableTemplateApiFailure)
                .build();
        return Retry.of("emailTemplateApiRetry", config);
    }

    @Bean
    public EmailTemplateService emailTemplateService(
            EmailTemplateApi emailTemplateApi,
            @Qualifier("emailTemplateApiRetry") Retry emailTemplateApiRetry,
            @Value("${funmarket.notification.template-api.cache-ttl:5m}")
            Duration cacheTtl) {
        return new EmailTemplateService(emailTemplateApi, emailTemplateApiRetry, cacheTtl);
    }

    @Bean
    public EmailTemplateRenderer emailTemplateRenderer() {
        return new EmailTemplateRenderer();
    }

    @Bean
    @ConditionalOnMissingBean(EmailNotification.class)
    public EmailNotification consumerEmailNotification(JavaMailSender javaMailSender) {
        return new EmailNotification(javaMailSender);
    }

    @Bean
    public EmailTemplateNotificationProcessor emailTemplateNotificationProcessor(
            EmailTemplateService emailTemplateService,
            EmailTemplateRenderer emailTemplateRenderer,
            EmailNotification emailNotification) {
        return new EmailTemplateNotificationProcessor(emailTemplateService, emailTemplateRenderer, emailNotification);
    }

    @Bean
    public EmailNotificationConsumer emailNotificationConsumer(
            tools.jackson.databind.ObjectMapper objectMapper,
            EmailTemplateNotificationProcessor processor) {
        return new EmailNotificationConsumer(objectMapper, processor);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory emailNotificationListenerContainerFactory(
            @Value("${funmarket.notification.rabbit.host:localhost}")
            String host,
            @Value("${funmarket.notification.rabbit.port:5671}")
            int port,
            @Value("${funmarket.notification.rabbit.ssl:true}")
            boolean ssl,
            @Value("${funmarket.notification.rabbit.virtual-host:notifications}")
            String virtualHost,
            @Value("${funmarket.notification.rabbit.username:}")
            String username,
            @Value("${funmarket.notification.rabbit.password:}")
            String password) {
        notificationConnectionFactory = new CachingConnectionFactory(host, port);
        notificationConnectionFactory.setVirtualHost(virtualHost);
        notificationConnectionFactory.setUsername(username);
        notificationConnectionFactory.setPassword(password);
        if (ssl) {
            try {
                notificationConnectionFactory.getRabbitConnectionFactory().useSslProtocol();
                log.info("RabbitMQ SSL configured [host={}, port={}, virtualHost={}]", host, port, virtualHost);
            } catch (NoSuchAlgorithmException | KeyManagementException exception) {
                notificationConnectionFactory.destroy();
                log.error("RabbitMQ SSL configuration failed [host={}, port={}, errorType={}, errorMessage={}]",
                        host, port, exception.getClass().getSimpleName(), exception.getMessage(), exception);
                throw new IllegalStateException("Unable to configure RabbitMQ SSL");
            }
        } else {
            log.warn("RabbitMQ SSL disabled [host={}, port={}, virtualHost={}]", host, port, virtualHost);
        }

        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(notificationConnectionFactory);
        factory.setDefaultRequeueRejected(false);
        log.info("RabbitMQ listener container configured [host={}, port={}, virtualHost={}, requeueRejected=false]",
                host, port, virtualHost);
        return factory;
    }

    @Override
    public void destroy() {
        if (notificationConnectionFactory != null) {
            notificationConnectionFactory.destroy();
        }
    }

    private static boolean isRetryableTemplateApiFailure(Throwable throwable) {
        if (throwable instanceof ResourceAccessException) {
            return true;
        }
        if (throwable instanceof HttpStatusCodeException) {
            int status = ((HttpStatusCodeException) throwable).getStatusCode().value();
            return status == 429 || status >= 500;
        }
        for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
