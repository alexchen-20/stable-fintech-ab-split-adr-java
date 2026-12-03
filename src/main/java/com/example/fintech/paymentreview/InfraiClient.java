package com.example.fintech.paymentreview;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;

public class InfraiClient {
    private static final String BASE_URL = "https://api.infrai.cc/v1";
    private static final int MAX_ATTEMPTS = 4;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;

    public InfraiClient() {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(), new ObjectMapper(), readApiKey());
    }

    public InfraiClient(HttpClient httpClient, ObjectMapper objectMapper, String apiKey) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
    }

    private static String readApiKey() {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("INFRAI_API_KEY is required");
        }
        return key;
    }

    public JsonNode request(String method, String path, Map<String, Object> payload) {
        int attempt = 0;
        while (true) {
            attempt++;
            try {
                HttpResponse<String> response = send(method, path, payload == null ? Collections.emptyMap() : payload);
                JsonNode envelope = objectMapper.readTree(response.body());
                if (!envelope.path("ok").asBoolean(false)) {
                    JsonNode error = envelope.path("error");
                    throw new InfraiError(error.path("code").asText("INFRAI_ERROR"), error.path("message").asText("Infrai call failed"), response.statusCode());
                }
                if (response.statusCode() == 429 && attempt < MAX_ATTEMPTS) {
                    sleep(backoffMillis(response, attempt));
                    continue;
                }
                if (response.statusCode() >= 500) {
                    throw new IOException("server error " + response.statusCode());
                }
                return envelope.path("data");
            } catch (InfraiError e) {
                if (e.getStatusCode() == 429 && attempt < MAX_ATTEMPTS) {
                    sleep(250L * (1L << (attempt - 1)));
                    continue;
                }
                throw e;
            } catch (IOException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                throw new RuntimeException("Infrai request failed", e);
            }
        }
    }

    private HttpResponse<String> send(String method, String path, Map<String, Object> payload) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json");

        String body = objectMapper.writeValueAsString(payload);
        if ("GET".equals(method)) {
            builder.method("GET", HttpRequest.BodyPublishers.noBody());
        } else {
            builder.method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private long backoffMillis(HttpResponse<String> response, int attempt) {
        Iterator<String> values = response.headers().allValues("Retry-After").iterator();
        if (values.hasNext()) {
            try {
                return Long.parseLong(values.next()) * 1000L;
            } catch (NumberFormatException ignored) {
            }
        }
        return 250L * (1L << (attempt - 1));
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }
}
