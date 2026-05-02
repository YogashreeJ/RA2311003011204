package com.affordmed.vehicle.service;

import com.affordmed.logging.Logger;
import com.affordmed.vehicle.model.Depot;
import com.affordmed.vehicle.model.ScheduleResult;
import com.affordmed.vehicle.model.VehicleTask;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Implements 0/1 Knapsack DP to select the optimal subset of vehicle tasks
 * for each depot, maximising total impact within the mechanic-hours budget.
 *
 * Time complexity:  O(n * W) where n = number of tasks, W = mechanic hours budget
 * Space complexity: O(n * W)
 */
@Service
public class SchedulerService {

    private final EvalApiService evalApiService;

    public SchedulerService(EvalApiService evalApiService) {
        this.evalApiService = evalApiService;
    }

    public List<ScheduleResult> computeScheduleForAllDepots() {
        Logger.Log("backend", "info", "service",
                "Starting vehicle maintenance scheduling for all depots");

        List<Depot> depots = evalApiService.fetchDepots();
        List<VehicleTask> tasks = evalApiService.fetchVehicleTasks();

        if (depots.isEmpty()) {
            Logger.Log("backend", "warn", "service", "No depots found; returning empty schedule");
            return List.of();
        }
        if (tasks.isEmpty()) {
            Logger.Log("backend", "warn", "service", "No vehicle tasks found; returning empty schedule");
            return List.of();
        }

        Logger.Log("backend", "debug", "service",
                "Running knapsack optimisation for " + depots.size()
                        + " depots and " + tasks.size() + " tasks");

        List<ScheduleResult> results = new ArrayList<>();
        for (Depot depot : depots) {
            ScheduleResult result = optimiseForDepot(depot, tasks);
            results.add(result);
            Logger.Log("backend", "info", "service",
                    "Depot " + depot.getId()
                            + " → selected " + result.getSelectedTaskIds().size()
                            + " tasks, totalImpact=" + result.getTotalImpactScore()
                            + ", hoursUsed=" + result.getTotalDurationUsed()
                            + "/" + depot.getMechanicHours());
        }

        Logger.Log("backend", "info", "service",
                "Scheduling complete for all " + depots.size() + " depots");
        return results;
    }

    public ScheduleResult computeScheduleForDepot(int depotId) {
        Logger.Log("backend", "info", "service",
                "Computing schedule for single depotId=" + depotId);

        List<Depot> depots = evalApiService.fetchDepots();
        List<VehicleTask> tasks = evalApiService.fetchVehicleTasks();

        Depot target = depots.stream()
                .filter(d -> d.getId() == depotId)
                .findFirst()
                .orElse(null);

        if (target == null) {
            Logger.Log("backend", "error", "service",
                    "Depot not found for depotId=" + depotId);
            throw new IllegalArgumentException("Depot not found: " + depotId);
        }

        return optimiseForDepot(target, tasks);
    }

    // ─── Core 0/1 Knapsack DP ────────────────────────────────────────────────

    private ScheduleResult optimiseForDepot(Depot depot, List<VehicleTask> tasks) {
        int n = tasks.size();
        int W = depot.getMechanicHours();

        // dp[i][w] = max impact using first i tasks with capacity w
        int[][] dp = new int[n + 1][W + 1];

        for (int i = 1; i <= n; i++) {
            VehicleTask task = tasks.get(i - 1);
            int weight = task.getDuration();
            int value  = task.getImpact();

            for (int w = 0; w <= W; w++) {
                dp[i][w] = dp[i - 1][w]; // don't take item i
                if (weight <= w) {
                    dp[i][w] = Math.max(dp[i][w], dp[i - 1][w - weight] + value);
                }
            }
        }

        // Back-track to find which tasks were selected
        List<String> selected = new ArrayList<>();
        int w = W;
        int totalDuration = 0;

        for (int i = n; i >= 1; i--) {
            if (dp[i][w] != dp[i - 1][w]) {
                VehicleTask task = tasks.get(i - 1);
                selected.add(task.getTaskId());
                totalDuration += task.getDuration();
                w -= task.getDuration();
            }
        }

        return new ScheduleResult(
                depot.getId(),
                depot.getMechanicHours(),
                dp[n][W],
                totalDuration,
                selected
        );
    }
}
