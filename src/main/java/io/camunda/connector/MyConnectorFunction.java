package io.camunda.connector;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.camunda.connector.api.annotation.OutboundConnector;
import io.camunda.connector.api.error.ConnectorException;
import io.camunda.connector.api.outbound.OutboundConnectorContext;
import io.camunda.connector.api.outbound.OutboundConnectorFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@OutboundConnector(
    name = "HTTPJSONCONNECTOR",
    inputVariables = {"url", "method", "headers", "body", "authentication", "timeout"},
    type = "io.camunda:custom-http-json:1"
)
public class MyConnectorFunction implements OutboundConnectorFunction {

    private static final Logger LOGGER = LoggerFactory.getLogger(MyConnectorFunction.class);
    
    // Java 21 optimized HttpClient with Virtual Threads
    private final HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_2)
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public Object execute(OutboundConnectorContext context) throws Exception {
        var connectorRequest = context.bindVariables(MyConnectorRequest.class);
        
        LOGGER.info("===== HTTP REQUEST =====");
        LOGGER.info("URL: {}", connectorRequest.getUrl());
        LOGGER.info("Method: {}", connectorRequest.getMethod());
        LOGGER.info("Timeout: {} ms", connectorRequest.getTimeout());
        
        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(connectorRequest.getUrl()))
                .timeout(Duration.ofMillis(connectorRequest.getTimeout()));

        // Set method
        String method = connectorRequest.getMethod().toUpperCase();
        if ("GET".equals(method)) {
            requestBuilder.GET();
        } else if ("POST".equals(method)) {
            requestBuilder.POST(HttpRequest.BodyPublishers.ofString(getRequestBody(connectorRequest.getBody())));
        } else if ("PUT".equals(method)) {
            requestBuilder.PUT(HttpRequest.BodyPublishers.ofString(getRequestBody(connectorRequest.getBody())));
        } else if ("DELETE".equals(method)) {
            requestBuilder.DELETE();
        } else {
            throw new ConnectorException("INVALID_METHOD", "Unsupported HTTP method: " + method);
        }

        // Parse and add user-provided headers
        Map<String, String> headersMap = new HashMap<>();
        if (connectorRequest.getHeaders() != null && !connectorRequest.getHeaders().isEmpty()) {
            try {
                headersMap = objectMapper.readValue(connectorRequest.getHeaders(), new TypeReference<Map<String, String>>() {});
            } catch (Exception e) {
                LOGGER.warn("Failed to parse headers JSON, using empty map: {}", e.getMessage());
            }
        }
        if (!headersMap.isEmpty()) {
            LOGGER.info("Request Headers: {}", headersMap);
            headersMap.forEach(requestBuilder::header);
        }

        // Handle authentication
        if (connectorRequest.getAuthentication() != null) {
            Authentication auth = connectorRequest.getAuthentication();
            if ("basic".equalsIgnoreCase(auth.getType())) {
                String credentials = auth.getUsername() + ":" + auth.getPassword();
                String encoded = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
                requestBuilder.header("Authorization", "Basic " + encoded);
                LOGGER.info("Using Basic Authentication");
            } else if ("bearer".equalsIgnoreCase(auth.getType())) {
                requestBuilder.header("Authorization", "Bearer " + auth.getToken());
                LOGGER.info("Using Bearer Authentication");
            }
        }

        // Set Content-Type if not already set and body is present
        if (connectorRequest.getBody() != null && !"GET".equals(method) && !"DELETE".equals(method)) {
            boolean contentTypeSet = false;
            String headers = connectorRequest.getHeaders();
            if (headers != null && !headers.isEmpty()) {
                contentTypeSet = headers.toLowerCase().contains("\"content-type\"");
            }
            if (!contentTypeSet) {
                requestBuilder.header("Content-Type", "application/json");
            }
        }

        // Set Accept header for JSON response
        requestBuilder.header("Accept", "application/json");

        HttpRequest request = requestBuilder.build();
        
        LOGGER.info("Sending HTTP request...");
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        
        LOGGER.info("===== HTTP RESPONSE =====");
        LOGGER.info("Status Code: {}", response.statusCode());
        LOGGER.info("Response Headers: {}", response.headers().map());
        LOGGER.info("Response Body: {}", response.body());

        MyConnectorResult result = new MyConnectorResult();
        result.setStatusCode(response.statusCode());

        // Collect response headers
        Map<String, String> responseHeaders = new HashMap<>();
        response.headers().map().forEach((k, v) -> responseHeaders.put(k, String.join(", ", v)));
        result.setHeaders(responseHeaders);

        result.setBody(response.body());

        if (response.statusCode() >= 400) {
            throw new ConnectorException("HTTP_ERROR", 
                "HTTP " + response.statusCode() + ": " + response.body());
        }

        return result;
    }

    private String getRequestBody(String body) {
        return (body == null || body.isBlank()) ? "" : body;
    }
}
