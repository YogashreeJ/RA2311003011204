package com.affordmed.logging;

/**
 * Valid stack values accepted by the evaluation log server.
 */
public enum LogStack {
    backend,
    frontend;

    public static boolean isValid(String stack) {
        for (LogStack s : values()) {
            if (s.name().equals(stack)) return true;
        }
        return false;
    }
}
