package com.marketx.common.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.marketx.common.error.ApiException;
import com.marketx.common.web.UserHeaders;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Builds RestClients for service-to-service calls on /internal/** endpoints.
 * Adds the internal key and correlation id, applies timeouts, and turns error responses
 * from the other service back into ApiExceptions with the same code, so e.g. a 422
 * INSUFFICIENT_BALANCE from Wallet reaches the Order service intact.
 */
@Component
public class InternalClientFactory {

    private final RestClient.Builder builder;
    private final ObjectMapper mapper;
    private final String internalKey;

    public InternalClientFactory(RestClient.Builder builder, ObjectMapper mapper,
                                 @Value("${marketx.internal-key}") String internalKey) {
        this.builder = builder;
        this.mapper = mapper;
        this.internalKey = internalKey;
    }

    public RestClient create(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(8000);
        return builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader(UserHeaders.INTERNAL_KEY, internalKey)
                .requestInterceptor((request, body, execution) -> {
                    String cid = MDC.get("correlationId");
                    if (cid != null) request.getHeaders().set(UserHeaders.CORRELATION_ID, cid);
                    return execution.execute(request, body);
                })
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                    int status = response.getStatusCode().value();
                    String code = status >= 500 ? "SERVICE_UNAVAILABLE" : "DOWNSTREAM_ERROR";
                    String message = "Downstream call failed with status " + status;
                    try {
                        byte[] bytes = response.getBody().readAllBytes();
                        if (bytes.length > 0) {
                            JsonNode node = mapper.readTree(bytes);
                            if (node.hasNonNull("code")) code = node.get("code").asText();
                            if (node.hasNonNull("message")) message = node.get("message").asText();
                        }
                    } catch (Exception ignored) {
                        // body was not our error JSON; keep defaults
                    }
                    HttpStatus mapped = status >= 500 ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.valueOf(status);
                    throw new ApiException(mapped, code, message);
                })
                .build();
    }
}
