package com.affordmed.vehicle.service;

import com.affordmed.logging.Logger;
import com.affordmed.vehicle.model.Depot;
import com.affordmed.vehicle.model.VehicleTask;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Service
public class EvalApiService {

    @Value("${eval.service.base-url}")
    private String baseUrl;

    @Value("${eval.service.auth-token}")
    private String authToken;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    public List<Depot> fetchDepots() {
        Logger.Log("backend", "info", "service", "Fetching depots from evaluation API");
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/depots"))
                    .header("Authorization", authToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                JsonNode depotsNode = root.get("depots");
                List<Depot> depots = new ArrayList<>();
                if (depotsNode != null && depotsNode.isArray()) {
                    for (JsonNode node : depotsNode) {
                        depots.add(objectMapper.treeToValue(node, Depot.class));
                    }
                }
                Logger.Log("backend", "info", "service",
                        "Successfully fetched " + depots.size() + " depots from evaluation API");
                return depots;
            } else {
                Logger.Log("backend", "error", "service",
                        "Failed to fetch depots. HTTP status: " + response.statusCode());
                return List.of();
            }
        } catch (Exception e) {
            Logger.Log("backend", "fatal", "service",
                    "Exception while fetching depots: " + e.getMessage());
            return List.of();
        }
    }

    public List<VehicleTask> fetchVehicleTasks() {
        Logger.Log("backend", "info", "service", "Fetching vehicle tasks from evaluation API");
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/vehicles"))
                    .header("Authorization", authToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(response.body());
                JsonNode vehiclesNode = root.get("vehicles");
                List<VehicleTask> tasks = new ArrayList<>();
                if (vehiclesNode != null && vehiclesNode.isArray()) {
                    for (JsonNode node : vehiclesNode) {
                        tasks.add(objectMapper.treeToValue(node, VehicleTask.class));
                    }
                }
                Logger.Log("backend", "info", "service",
                        "Successfully fetched " + tasks.size() + " vehicle tasks from evaluation API");
                return tasks;
            } else {
                Logger.Log("backend", "error", "service",
                        "Failed to fetch vehicle tasks. HTTP status: " + response.statusCode());
                return List.of();
            }
        } catch (Exception e) {
            Logger.Log("backend", "fatal", "service",
                    "Exception while fetching vehicle tasks: " + e.getMessage());
            return List.of();
        }
    }
}
