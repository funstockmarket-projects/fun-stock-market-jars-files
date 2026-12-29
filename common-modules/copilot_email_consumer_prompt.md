# Task: Template email consumer in `common-modules`

## Before writing code
1. Read the project: build file, Java and Spring Boot versions, the existing email code
   (NotificationService, EmailNotification, NotificationFactory, Notification),
   how consuming apps pick up its beans, and any RabbitMQ and Resilience4j setup.
2. Tell me your understanding, the files you will create or change, and your questions.
3. Wait for my "go".

## Scope
Consumer only. Do NOT build the producer or the template CRUD API.

## Flow
Queue message -> validate -> fetch template from API -> fill placeholders -> send email.

## Message contract (JSON; the producer will follow this)
{
  "messageId": "uuid",
  "templateType": "TRADE_ORDER",
  "recipients": ["user@gmail.com"],
  "data": { "userName": "Asha", "stockSymbol": "TCS", "quantity": 10 }
}

## Template API (already built, in fun-stock-market-config-server; do not change it)
GET {baseUrl}/api/email-templates/type/{templateType}
- Auth: HTTP Basic, username and password from properties. No login call, no JWT.
- Use an account with role APPLICATION_SERVICE (read is enough).
- 200 body: id, templateType, subject, htmlBody, requiredPlaceholders (array of
  names without braces), active, version, createdAt, updatedAt. Ignore unknown fields.
- 404: no ACTIVE template for that type. 401/403: wrong credentials or role.
- Errors look like: { "timestamp", "status", "error", "fieldErrors" }.
- templateType matches ^[A-Z][A-Z0-9_]{2,49}$. Check it before calling the API.
- Call it through its own client bean, with connect and read timeouts.
- Cache successful responses for a configurable time (default 5 minutes).
  Do not cache errors.
- 404, 401 and 403: do not retry; log a clear reason and dead-letter.
- Require an https base URL (http only for localhost): Basic auth sends the
  password on every request. Do not add it to a shared RestTemplate.

## Filling the template
- Placeholders look like {{userName}} (letters, digits, underscore; no spaces). Values come ONLY from `data` in the message.
- Every name in requiredPlaceholders must have a non-null value in `data`,
  otherwise do not send; dead-letter the message.
- Ignore extra keys. HTML-escape values in the body. Remove CR/LF from subject values.
- Never send a mail that still contains {{...}}.

## Retry (Resilience4j)
Add a new instance; leave `instrumentApiRetry` unchanged.
resilience4j.retry.instances.emailTemplateApiRetry.maxAttempts=3
resilience4j.retry.instances.emailTemplateApiRetry.waitDuration=5s
resilience4j.retry.instances.emailTemplateApiRetry.enableExponentialBackoff=true
resilience4j.retry.instances.emailTemplateApiRetry.exponentialBackoffMultiplier=2
- Retry connection errors, timeouts, 429 and 5xx. Do not retry 400, 401, 403 or 404.
- Make sure retry really applies (no self-invocation of an annotated method).
- When attempts run out, reject without requeue so the broker sends it to the DLQ.
- No endless redelivery for any failure, including bad JSON.

## RabbitMQ
- Already created: vhost `notifications`, queue `notification.queue`,
  exchange `notification.exchange`, key `trade.order`, DLX `notification.dlx`.
- Use a separate connection and listener container factory for this consumer.
  Do NOT expose its ConnectionFactory as a bean: that would replace the app's
  `spring.rabbitmq.*` connection, which Spring Cloud Bus uses.
- Declare NO queues, exchanges or bindings (the user has no configure permission).
- The consumer starts only if `funmarket.notification.consumer.enabled=true`
  (default false), so other apps using this jar are not affected.

## Email code rewrite
- Keep existing public classes and method signatures working.
  User registration email uses them and must not break.
- Send real HTML bodies as given. Never send "Invalid Date" or raw HTML as text.
- The plain-text version must not contain CSS or title text.
- Handle Spring MailException and return or throw failures clearly.
- Replace java.rmi.ServerException if that can be done without breaking callers.
- Remove the `Precedence: bulk` header. Mask email addresses in logs.
- Keep Telegram behaviour working.
- Retry a failed send at most once, only for temporary errors, never for
  bad credentials or invalid addresses.

## Properties (every value comes from properties; secrets from env variables)
spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=${MAIL_USERNAME}
spring.mail.from=${MAIL_FROM}
spring.mail.password=${MAIL_PASSWORD}
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true
spring.mail.properties.mail.smtp.connectiontimeout=5000
spring.mail.properties.mail.smtp.timeout=5000
spring.mail.properties.mail.smtp.writetimeout=5000

funmarket.notification.consumer.enabled=true
funmarket.notification.rabbit.host=${NOTIFY_RABBIT_HOST}
funmarket.notification.rabbit.port=${NOTIFY_RABBIT_PORT}
funmarket.notification.rabbit.ssl=true
funmarket.notification.rabbit.virtual-host=notifications
funmarket.notification.rabbit.username=${NOTIFY_RABBIT_USERNAME}
funmarket.notification.rabbit.password=${NOTIFY_RABBIT_PASSWORD}
funmarket.notification.rabbit.queue=notification.queue
funmarket.notification.template-api.base-url=${TEMPLATE_API_URL}
funmarket.notification.template-api.username=${TEMPLATE_API_USERNAME}
funmarket.notification.template-api.password=${TEMPLATE_API_PASSWORD}
funmarket.notification.template-api.cache-ttl=5m

## Duplicates and logging
- Skip a messageId already sent recently (small in-memory cache; best effort).
- Log messageId, templateType and outcome. Never log passwords, tokens,
  the message data or full email addresses.

## Tests
Placeholder filling, missing value, inactive or unknown template, API down then
recovering, retries exhausted, consumer disabled, existing registration path.

## Output
Complete files, not snippets. Then list new dependencies, properties and the
new jar version (current 1.0.26). Run the build and tests, or say you did not.
