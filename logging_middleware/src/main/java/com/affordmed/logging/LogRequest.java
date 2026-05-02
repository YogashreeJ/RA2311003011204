package com.affordmed.logging;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Request body sent to the evaluation log server.
 */
public class LogRequest {

    @JsonProperty("stack")
    private final String stack;

    @JsonProperty("level")
    private final String level;

    @JsonProperty("package")
    private final String pkg;

    @JsonProperty("message")
    private final String message;

    public LogRequest(String stack, String level, String pkg, String message) {
        this.stack = stack;
        this.level = level;
        this.pkg = pkg;
        this.message = message;
    }

    public String getStack()   { return stack; }
    public String getLevel()   { return level; }
    public String getPkg()     { return pkg; }
    public String getMessage() { return message; }
}
