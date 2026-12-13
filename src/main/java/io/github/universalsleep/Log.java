package io.github.universalsleep;

import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Logging with a per-key cooldown so repeated events (some fire every tick) do not flood the log. */
public final class Log {
    private static final Logger LOGGER = LoggerFactory.getLogger("UniversalSleepOverride");
    private static final String PREFIX = "[UniversalSleepOverride] ";
    private static final long COOLDOWN_MS = 60_000L;
    private static final Map<String, Long> LAST = new HashMap<>();

    private Log() {}

    public static void info(String message) {
        LOGGER.info(PREFIX + message);
    }

    public static void warn(String message, Throwable error) {
        LOGGER.warn(PREFIX + message, error);
    }

    public static void debug(String message) {
        if (Config.get(Config.DEBUG)) {
            LOGGER.info(PREFIX + "[debug] " + message);
        }
    }

    public static synchronized void once(String key, String message) {
        long now = System.currentTimeMillis();
        Long last = LAST.get(key);
        if (last == null || now - last >= COOLDOWN_MS) {
            if (LAST.size() > 500) {
                LAST.clear();
            }
            LAST.put(key, now);
            LOGGER.info(PREFIX + message);
        }
    }
}
