package io.github.mccreeper1318.pinnaclestats;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Paper disables plugins before its last player save. Flush online player
 * statistics before reading them during an orderly stop, but do not force
 * a save on a normal plugin disable or an unsafe shutdown thread.
 */
final class ShutdownStatsRefresh {
    private ShutdownStatsRefresh() {}

    static void run(
            boolean enabled,
            BooleanSupplier serverStopping,
            BooleanSupplier primaryThread,
            BooleanSupplier hasOnlinePlayers,
            Runnable savePlayers,
            Runnable refresh,
            Runnable exportLocal,
            Consumer<String> warn
    ) {
        if (!enabled) return;

        try {
            if (serverStopping.getAsBoolean()) {
                // Waiting for a main-thread save from an emergency stop thread
                // could deadlock. Preserve the previous export in that case.
                if (!primaryThread.getAsBoolean()) {
                    warn.accept("Skipping final stats refresh: server shutdown is not on the primary thread.");
                    return;
                }
                if (hasOnlinePlayers.getAsBoolean()) {
                    savePlayers.run();
                }
            }
            refresh.run();
            if (exportLocal != null) {
                exportLocal.run();
            }
        } catch (RuntimeException ex) {
            // Do not refresh/export stale files if the required save failed.
            warn.accept("Could not complete final stats refresh/export: " + ex.getMessage());
        }
    }
}
