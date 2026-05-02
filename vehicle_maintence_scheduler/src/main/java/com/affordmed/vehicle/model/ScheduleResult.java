package com.affordmed.vehicle.model;

import java.util.List;

public class ScheduleResult {

    private int depotId;
    private int mechanicHoursBudget;
    private int totalImpactScore;
    private int totalDurationUsed;
    private List<String> selectedTaskIds;

    public ScheduleResult(int depotId, int mechanicHoursBudget,
                          int totalImpactScore, int totalDurationUsed,
                          List<String> selectedTaskIds) {
        this.depotId = depotId;
        this.mechanicHoursBudget = mechanicHoursBudget;
        this.totalImpactScore = totalImpactScore;
        this.totalDurationUsed = totalDurationUsed;
        this.selectedTaskIds = selectedTaskIds;
    }

    public int getDepotId()              { return depotId; }
    public int getMechanicHoursBudget()  { return mechanicHoursBudget; }
    public int getTotalImpactScore()     { return totalImpactScore; }
    public int getTotalDurationUsed()    { return totalDurationUsed; }
    public List<String> getSelectedTaskIds() { return selectedTaskIds; }
}
