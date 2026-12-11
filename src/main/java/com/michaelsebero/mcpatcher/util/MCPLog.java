package com.michaelsebero.mcpatcher.util;

import com.michaelsebero.mcpatcher.MCPConfig;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** The mod's logger, a warn-once guard (reset on every reload) and optional debug output. */
public final class MCPLog {

    public static final Logger LOG = LogManager.getLogger("MCPatcher");

    private static final Set<String> WARNED = Collections.synchronizedSet(new HashSet<>());

    private MCPLog() {
    }

    public static void info(String message, Object... args) {
        LOG.info(message, args);
    }

    public static void warn(String message, Object... args) {
        LOG.warn(message, args);
    }

    /** Logs only when {@code debugLogging} is enabled in the config. */
    public static void debug(String message, Object... args) {
        if (MCPConfig.debugLogging) {
            LOG.info("[debug] " + message, args);
        }
    }

    /** Logs {@code message} only the first time {@code key} is seen since the last reload. */
    public static void warnOnce(String key, String message) {
        if (WARNED.add(key)) {
            LOG.warn(message);
        }
    }

    public static void resetWarnOnce() {
        WARNED.clear();
    }
}
