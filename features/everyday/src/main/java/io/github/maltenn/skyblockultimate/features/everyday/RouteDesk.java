package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.InstantSource;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** One window per category. Keep only the last pending message and its destination. */
final class RouteDesk {
    record Delivery(String destination, String text) {}

    private static final class Window {
        long next = Long.MIN_VALUE;
        long pending;
        String text;
        String destination;
    }

    private final InstantSource clock;
    private final BiConsumer<String, Delivery> output;
    private final Map<String, Window> windows = new LinkedHashMap<>();
    private long routed;
    private String lastRoute;

    RouteDesk(InstantSource clock, BiConsumer<String, Delivery> output) {
        this.clock = clock;
        this.output = output;
    }

    void route(String category, String destination, String text) {
        long now = clock.millis();
        Window window = windows.computeIfAbsent(category, ignored -> new Window());
        // A new packet may beat the scheduled flush to an expired window.
        sendIfDue(category, window, now);
        window.text = text;
        window.destination = destination;
        window.pending++;
        routed++;
        lastRoute = destination;
        sendIfDue(category, window, now);
    }

    void flush() {
        long now = clock.millis();
        windows.forEach((category, window) -> sendIfDue(category, window, now));
    }

    private void sendIfDue(String category, Window window, long now) {
        if (window.pending == 0 || now < window.next) return;
        String text = window.text + (window.pending > 1 ? "  ×" + window.pending : "");
        window.pending = 0;
        window.next = now + 1000;
        output.accept(category, new Delivery(window.destination, text));
    }

    long routed() {
        return routed;
    }

    String lastRoute() {
        return lastRoute;
    }
}
