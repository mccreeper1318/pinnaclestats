package io.github.mccreeper1318.pinnaclestats;

import java.util.UUID;
import java.util.function.Consumer;

/** Refresh a departing player by UUID after Paper has finished quit processing. */
final class DeferredQuitRefresh {
    private DeferredQuitRefresh() {}

    static void schedule(UUID playerId, Consumer<Runnable> nextTick, Consumer<String> refresh) {
        String identifier = playerId.toString();
        nextTick.accept(() -> refresh.accept(identifier));
    }
}
