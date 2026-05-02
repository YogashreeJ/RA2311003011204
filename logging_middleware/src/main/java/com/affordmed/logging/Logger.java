package com.affordmed.logging;

import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Logging Middleware — reusable package for the AffordMed evaluation.
 *
 * Usage:
 *   Logger.Log("backend", "info", "service", "User registration completed for userId=42");
 *   Logger.Log("backend", "error", "db", "DB connection timeout after 30s");
 *   Logger.Log("backend", "fatal", "handler", "received string, expected bool");
 *
 * The API endpoint is a protected route. Set the auth token via:
 *   Logger.setAuthToken("Bearer <token>");
 * or via the environment variable LOG_AUTH_TOKEN.
 */
public class Logger {

    private static final String LOG_SERVER_URL = "http://20.207.122.201/evaluation-service/logs";
    private static final MediaType JSON_MEDIA_TYPE = MediaType.get("application/json; charset=utf-8");

    private static final ObjectMapper objectMapper = new ObjectMapper();

    private static final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build();

    // Auth token — can be set programmatically or via environment variable
    private static String authToken = System.getenv("LOG_AUTH_TOKEN") != null
            ? System.getenv("LOG_AUTH_TOKEN")
            : "";

    private Logger() { /* utility class */ }

    /**
     * Set the Bearer auth token used for requests to the log server.
     *
     * @param token Full header value, e.g. "Bearer eyJhbGci..."
     */
    public static void setAuthToken(String token) {
        authToken = token;
    }

    /**
     * Core reusable Log function.
     *
     * @param stack   Stack identifier: "backend" or "frontend" (lowercase)
     * @param level   Log level: "debug" | "info" | "warn" | "error" | "fatal" (lowercase)
     * @param pkg     Package/layer: "controller" | "service" | "db" | "handler" | "middleware" | etc. (lowercase)
     * @param message Human-readable description of the event
     * @return LogResponse from the server, or null if the call fails
     */
    public static LogResponse Log(String stack, String level, String pkg, String message) {
        // Validate inputs before sending
        if (!LogStack.isValid(stack)) {
            System.err.println("[LoggingMiddleware] Invalid stack value: " + stack
                    + ". Must be one of: backend, frontend");
            return null;
        }
        if (!LogLevel.isValid(level)) {
            System.err.println("[LoggingMiddleware] Invalid level value: " + level
                    + ". Must be one of: debug, info, warn, error, fatal");
            return null;
        }
        if (!LogPackage.isValid(pkg)) {
            System.err.println("[LoggingMiddleware] Invalid package value: " + pkg
                    + ". Must be a valid package name.");
            return null;
        }

        LogRequest logRequest = new LogRequest(stack, level, pkg, message);

        try {
            String jsonBody = objectMapper.writeValueAsString(logRequest);

            Request.Builder requestBuilder = new Request.Builder()
                    .url(LOG_SERVER_URL)
                    .post(RequestBody.create(jsonBody, JSON_MEDIA_TYPE));

            if (authToken != null && !authToken.isBlank()) {
                requestBuilder.addHeader("Authorization", authToken);
            }

            Request request = requestBuilder.build();

            try (Response response = httpClient.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String responseBody = response.body().string();
                    LogResponse logResponse = objectMapper.readValue(responseBody, LogResponse.class);
                    System.out.printf("[LoggingMiddleware] [%s] [%s] [%s] %s → logID=%s%n",
                            stack, level.toUpperCase(), pkg, message, logResponse.getLogID());
                    return logResponse;
                } else {
                    System.err.printf("[LoggingMiddleware] Log server returned HTTP %d for message: %s%n",
                            response.code(), message);
                    return null;
                }
            }
        } catch (IOException e) {
            System.err.println("[LoggingMiddleware] Failed to send log to server: " + e.getMessage());
            return null;
        }
    }

    // ─── Convenience wrappers ────────────────────────────────────────────────

    public static LogResponse debug(String pkg, String message) {
        return Log("backend", "debug", pkg, message);
    }

    public static LogResponse info(String pkg, String message) {
        return Log("backend", "info", pkg, message);
    }

    public static LogResponse warn(String pkg, String message) {
        return Log("backend", "warn", pkg, message);
    }

    public static LogResponse error(String pkg, String message) {
        return Log("backend", "error", pkg, message);
    }

    public static LogResponse fatal(String pkg, String message) {
        return Log("backend", "fatal", pkg, message);
    }
}
