package com.affordmed.vehicle.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class VehicleTask {

    @JsonProperty("TaskID")
    private String taskId;

    @JsonProperty("Duration")
    private int duration;   // hours — the "weight" in the knapsack

    @JsonProperty("Impact")
    private int impact;     // importance score — the "value" in the knapsack

    public String getTaskId()  { return taskId; }
    public int getDuration()   { return duration; }
    public int getImpact()     { return impact; }

    public void setTaskId(String taskId)   { this.taskId = taskId; }
    public void setDuration(int duration)  { this.duration = duration; }
    public void setImpact(int impact)      { this.impact = impact; }
}
