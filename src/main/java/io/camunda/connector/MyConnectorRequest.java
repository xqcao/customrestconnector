package io.camunda.connector;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;

public class MyConnectorRequest {
    @NotEmpty
    @JsonProperty("url")
    private String url;

    @NotEmpty
    @JsonProperty("method")
    private String method;

    @JsonDeserialize(using = HeadersJsonDeserializer.class)
    @JsonProperty("headers")
    private String headers;

    @JsonProperty("body")
    private String body;

    @Valid
    @JsonProperty("authentication")
    private Authentication authentication;

    @JsonProperty("timeout")
    private long timeout = 30000;

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public String getHeaders() {
        return headers;
    }

    public void setHeaders(String headers) {
        this.headers = headers;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public Authentication getAuthentication() {
        return authentication;
    }

    public void setAuthentication(Authentication authentication) {
        this.authentication = authentication;
    }

    public long getTimeout() {
        return timeout;
    }

    public void setTimeout(long timeout) {
        this.timeout = timeout;
    }
}
