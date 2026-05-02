package com.affordmed.logging;

/**
 * Valid package values accepted by the evaluation log server.
 *
 * Backend-only:  cache, controller, cron_job, db, domain, handler, repository, route, service
 * Frontend-only: api, component, hook, page, state, style
 * Both:          auth, config, middleware, utils
 */
public enum LogPackage {
    // Backend-only
    cache,
    controller,
    cron_job,
    db,
    domain,
    handler,
    repository,
    route,
    service,
    // Frontend-only
    api,
    component,
    hook,
    page,
    state,
    style,
    // Shared
    auth,
    config,
    middleware,
    utils;

    public static boolean isValid(String pkg) {
        for (LogPackage p : values()) {
            if (p.name().equals(pkg)) return true;
        }
        return false;
    }
}
