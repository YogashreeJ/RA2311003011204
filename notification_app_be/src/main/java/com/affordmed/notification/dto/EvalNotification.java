package com.affordmed.notification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class EvalNotification {

    @JsonProperty("ID")
    private String id;

    @JsonProperty("Type")
    private String type;

    @JsonProperty("Message")
    private String message;

    @JsonProperty("Timestamp")
    private String timestamp;

    public String getId()        { return id; }
    public String getType()      { return type; }
    public String getMessage()   { return message; }
    public String getTimestamp() { return timestamp; }
}
