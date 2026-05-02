package com.affordmed.logging;

/**
 * Valid log levels accepted by the evaluation log server.
 */
public enum LogLevel {
    debug,
    info,
    warn,
    error,
    fatal;

    public static boolean isValid(String level) {
        for (LogLevel l : values()) {
            if (l.name().equals(level)) return true;
        }
        return false;
    }
}
