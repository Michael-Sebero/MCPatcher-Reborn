package com.michaelsebero.mcpatcher.cem;

import com.michaelsebero.mcpatcher.cem.core.ContentLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.HashSet;
import java.util.Set;

/** The mod's single {@code CEM} logger, the content-warning sink and the warn-once guard. */
public final class CemLog implements ContentLog {

    public static final Logger LOG = LogManager.getLogger("MCPatcher/CEM");

    /** Content warnings, prefixed with the offending file. */
    public static final CemLog CONTENT = new CemLog();

    private static final Set<String> WARNED = new HashSet<>();

    private CemLog() {
    }

    @Override
    public void warn(String file, String message) {
        LOG.warn("{}: {}", file, message);
    }

    /** Logs {@code message} only the first time {@code key} is seen since the last reload. */
    public static void warnOnce(String key, String message) {
        if (WARNED.add(key)) {
            LOG.warn(message);
        }
    }

    /** Called at the start of every reload so that warn-once conditions may be reported again. */
    public static void resetWarnOnce() {
        WARNED.clear();
    }
}
