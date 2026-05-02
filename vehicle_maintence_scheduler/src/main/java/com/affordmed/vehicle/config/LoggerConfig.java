package com.affordmed.vehicle.config;

import com.affordmed.logging.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;

@Configuration
public class LoggerConfig {

    @Value("${eval.service.auth-token}")
    private String authToken;

    @PostConstruct
    public void initLogger() {
        Logger.setAuthToken(authToken);
        Logger.Log("backend", "info", "config",
                "Vehicle Maintenance Scheduler application started — logging middleware initialised");
    }
}
