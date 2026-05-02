package com.affordmed.logging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Response body from the evaluation log server.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class LogResponse {

    @JsonProperty("logID")
    private String logID;

    @JsonProperty("message")
    private String message;

    public String getLogID()   { return logID; }
    public String getMessage() { return message; }

    @Override
    public String toString() {
        return "LogResponse{logID='" + logID + "', message='" + message + "'}";
    }
}
