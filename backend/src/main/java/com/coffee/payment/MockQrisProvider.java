package com.coffee.payment;

import com.coffee.payment.PaymentDtos.WebhookEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Simulated QRIS provider. No real provider and no real money.
 * simulate() behaves like a real provider would: it sends a signed webhook to our own backend.
 */
@Component
public class MockQrisProvider implements PaymentProvider {

    private static final Logger log = LoggerFactory.getLogger(MockQrisProvider.class);

    private final WebhookSigner signer;
    private final ObjectMapper objectMapper;
    private final Environment environment;
    private final Clock clock;
    private final RestClient restClient;

    public MockQrisProvider(WebhookSigner signer, ObjectMapper objectMapper, Environment environment, Clock clock) {
        this.signer = signer;
        this.objectMapper = objectMapper;
        this.environment = environment;
        this.clock = clock;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public String createQrPayload(String reference, long amountIdr) {
        return "SIMULATED-QRIS|ref=" + reference + "|amount=" + amountIdr + "|NO-REAL-PAYMENT";
    }

    @Override
    public void simulate(String reference, long amountIdr, String outcome) {
        WebhookEvent event = new WebhookEvent(UUID.randomUUID().toString(), reference, amountIdr, outcome,
                Instant.now(clock));
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not build the webhook event", e);
        }
        // Read the URL now (not at start-up): in tests the server port is only known after start-up.
        String url = environment.getRequiredProperty("app.payment.webhook-url");
        try {
            restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-Signature", signer.sign(body))
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            // The webhook said no (for example the payment expired meanwhile). The caller re-reads the payment.
            log.warn("Simulated webhook was rejected with HTTP {}", e.getStatusCode().value());
        } catch (RestClientException e) {
            log.warn("Simulated webhook could not be sent ({})", e.getClass().getSimpleName());
        }
    }
}
