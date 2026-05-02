package com.affordmed.vehicle.controller;

import com.affordmed.logging.Logger;
import com.affordmed.vehicle.model.ScheduleResult;
import com.affordmed.vehicle.service.SchedulerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/vehicle-scheduling")
public class SchedulerController {

    private final SchedulerService schedulerService;

    public SchedulerController(SchedulerService schedulerService) {
        this.schedulerService = schedulerService;
    }

    /**
     * GET /api/v1/vehicle-scheduling/schedule
     * Returns the optimal task schedule for ALL depots.
     */
    @GetMapping("/schedule")
    public ResponseEntity<List<ScheduleResult>> getAllDepotSchedules() {
        Logger.Log("backend", "info", "controller",
                "GET /api/v1/vehicle-scheduling/schedule — computing schedules for all depots");
        try {
            List<ScheduleResult> results = schedulerService.computeScheduleForAllDepots();
            Logger.Log("backend", "info", "controller",
                    "Returning schedules for " + results.size() + " depots");
            return ResponseEntity.ok(results);
        } catch (Exception e) {
            Logger.Log("backend", "error", "controller",
                    "Error computing all depot schedules: " + e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * GET /api/v1/vehicle-scheduling/schedule/{depotId}
     * Returns the optimal task schedule for a specific depot.
     */
    @GetMapping("/schedule/{depotId}")
    public ResponseEntity<ScheduleResult> getDepotSchedule(@PathVariable int depotId) {
        Logger.Log("backend", "info", "controller",
                "GET /api/v1/vehicle-scheduling/schedule/" + depotId);
        try {
            ScheduleResult result = schedulerService.computeScheduleForDepot(depotId);
            Logger.Log("backend", "info", "controller",
                    "Returning schedule for depotId=" + depotId
                            + " → impact=" + result.getTotalImpactScore());
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            Logger.Log("backend", "warn", "controller",
                    "Depot not found: depotId=" + depotId);
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            Logger.Log("backend", "error", "controller",
                    "Error computing schedule for depotId=" + depotId + ": " + e.getMessage());
            return ResponseEntity.internalServerError().build();
        }
    }
}
