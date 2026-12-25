package com.coffee.recommendation;

import com.coffee.common.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

/**
 * Calls the ML service: POST {app.ml.base-url}/predict within a total budget of app.ml.timeout-ms
 * (connect timeout min(500, total / 4) ms, read timeout = the rest).
 * Any problem (down, slow, non-2xx, bad body, wrong number of scores, score outside 0..1) becomes
 * 503 ML_UNAVAILABLE. There is no fallback: we never invent recommendations.
 * The feature payload is never logged.
 */
@Component
public class MlClient {

    public static final String UNAVAILABLE_MESSAGE =
            "Recommendation service is unavailable right now. Please try again later. Ordering still works.";

    private static final Logger log = LoggerFactory.getLogger(MlClient.class);

    private final RestClient restClient;

    public MlClient(RestClient.Builder builder,
                    @Value("${app.ml.base-url}") String baseUrl,
                    @Value("${app.ml.timeout-ms}") int timeoutMs) {
        // One total budget (2 s by default): a short connect timeout, the rest for reading the answer.
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs(timeoutMs));
        factory.setReadTimeout(readTimeoutMs(timeoutMs));
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory).build();
    }

    /** Connect timeout: a quarter of the total budget, at most 500 ms (2000 -> 500). */
    static int connectTimeoutMs(int totalMs) {
        return Math.min(500, totalMs / 4);
    }

    /** Read timeout: what is left of the total budget after connecting (2000 -> 1500). */
    static int readTimeoutMs(int totalMs) {
        return totalMs - connectTimeoutMs(totalMs);
    }

    record PredictRequest(List<MlFeatures> items) {
    }

    record PredictResponse(List<Double> scores, String model) {
    }

    /** Returns one score in [0, 1] per row, in the same order as the rows. */
    public List<Double> predict(List<MlFeatures> rows) {
        PredictResponse response;
        try {
            response = restClient.post()
                    .uri("/predict")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(new PredictRequest(rows))
                    .retrieve()
                    .body(PredictResponse.class);
        } catch (RestClientException | IllegalArgumentException e) {
            // Only the exception type: the message could contain the request.
            log.warn("ML service call failed ({})", e.getClass().getSimpleName());
            throw unavailable();
        }
        if (response == null || response.scores() == null || response.scores().size() != rows.size()) {
            log.warn("ML service returned a wrong number of scores");
            throw unavailable();
        }
        for (Double score : response.scores()) {
            if (score == null || score.isNaN() || score < 0.0 || score > 1.0) {
                log.warn("ML service returned a score outside 0..1");
                throw unavailable();
            }
        }
        return response.scores();
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ML_UNAVAILABLE", UNAVAILABLE_MESSAGE);
    }
}
