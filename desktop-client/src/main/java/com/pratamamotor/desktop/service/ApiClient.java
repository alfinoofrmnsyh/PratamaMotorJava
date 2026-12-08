package com.pratamamotor.desktop.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.pratamamotor.desktop.config.AppConfig;
import com.pratamamotor.desktop.config.SessionState;
import com.pratamamotor.desktop.model.ApiModels.ApiResponse;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

public class ApiClient {

    public static class ApiException extends RuntimeException {
        public ApiException(String message) {
            super(message);
        }
    }

    private final AppConfig config;
    private final HttpClient httpClient;
    private final ObjectMapper mapper;

    public ApiClient(AppConfig config) {
        this.config = config;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public AppConfig getConfig() {
        return config;
    }

    public <T> T get(String path, Class<T> responseType) {
        return send("GET", path, null, mapper.getTypeFactory().constructType(responseType));
    }

    public <T> List<T> getList(String path, Class<T> elementType) {
        JavaType listType = mapper.getTypeFactory().constructCollectionType(List.class, elementType);
        return send("GET", path, null, listType);
    }

    public <T> T post(String path, Object body, Class<T> responseType) {
        return send("POST", path, body, mapper.getTypeFactory().constructType(responseType));
    }

    public <T> T patch(String path, Object body, Class<T> responseType) {
        return send("PATCH", path, body, mapper.getTypeFactory().constructType(responseType));
    }

    public static String encodeParam(String val) {
        return URLEncoder.encode(val != null ? val : "", StandardCharsets.UTF_8);
    }

    private <T> T send(String method, String path, Object body, JavaType dataType) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(config.apiBaseUrl() + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/json");

            if (SessionState.isAuthenticated()) {
                builder.header("Authorization", "Bearer " + SessionState.getJwtToken());
            }

            if (body != null) {
                String json = mapper.writeValueAsString(body);
                builder.header("Content-Type", "application/json");
                builder.method(method, HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }

            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            JavaType wrapperType = mapper.getTypeFactory().constructParametricType(ApiResponse.class, dataType);
            ApiResponse<T> parsed = mapper.readValue(response.body(), wrapperType);

            if (response.statusCode() >= 400 || !parsed.success()) {
                String msg = (parsed != null && parsed.message() != null && !parsed.message().isBlank())
                        ? parsed.message()
                        : "Gagal terhubung ke server (HTTP " + response.statusCode() + ").";
                throw new ApiException(msg);
            }
            return parsed.data();
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException("Tidak dapat terhubung ke API (" + config.apiBaseUrl() + "): " + ex.getMessage());
        }
    }
}
