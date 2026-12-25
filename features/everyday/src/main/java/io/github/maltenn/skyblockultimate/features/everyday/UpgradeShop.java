package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** The upgrades the open Community Shop offers. */
record UpgradeShop(List<Offer> offers) {
    enum Kind {
        ACCOUNT("Account"), PROFILE("Profile");

        final String title;

        Kind(String title) { this.title = title; }
    }

    enum State { RUNNING, READY, STARTABLE, OTHER }

    record Offer(Kind kind, String name, State state, Duration duration) {}

    /** The tab marks are panes in slots 10 to 14, lime below the open tab. SkyHanni UpgradeReminder.kt reads slot 11. */
    static Optional<UpgradeShop> read(Menu menu) {
        if (!menu.type().equals("community_shop") || menu.item(11)
                .filter(mark -> mark.itemId().equals("minecraft:lime_stained_glass_pane")).isEmpty()) return Optional.empty();
        List<Offer> offers = new ArrayList<>();
        for (var item : menu.items()) {
            Kind kind = null;
            State state = State.OTHER;
            var duration = Duration.ZERO;
            for (String raw : item.lore()) {
                String line = raw.strip();
                var type = UpgradePatterns.TYPE.compiled().matcher(line);
                var length = UpgradePatterns.DURATION.compiled().matcher(line);
                if (type.matches()) kind = Kind.valueOf(type.group("type").toUpperCase(Locale.ROOT));
                else if (length.matches()) duration = ReminderTime.total(length.group("duration")).orElse(Duration.ZERO);
                else if (matches(UpgradePatterns.READY, line)) state = State.READY;
                else if (matches(UpgradePatterns.RUNNING, line)) state = State.RUNNING;
                else if (matches(UpgradePatterns.STARTABLE, line)) state = State.STARTABLE;
            }
            if (kind != null) offers.add(new Offer(kind, item.name().strip(), state, duration));
        }
        return offers.isEmpty() ? Optional.empty() : Optional.of(new UpgradeShop(List.copyOf(offers)));
    }

    private static boolean matches(io.github.maltenn.skyblockultimate.api.text.TextPattern pattern, String line) {
        return pattern.compiled().matcher(line).matches();
    }

    /** What runs or waits to be claimed, at most one of each kind. */
    Map<Kind, Offer> active() {
        var found = new EnumMap<Kind, Offer>(Kind.class);
        for (var offer : offers) {
            if (offer.state == State.RUNNING || offer.state == State.READY) found.putIfAbsent(offer.kind, offer);
        }
        return found;
    }

    boolean lists(Kind kind) {
        return offers.stream().anyMatch(o -> o.kind == kind);
    }

    boolean startable(Kind kind) {
        return offers.stream().anyMatch(o -> o.kind == kind && o.state == State.STARTABLE);
    }

    Optional<Offer> named(String name) {
        return offers.stream().filter(o -> o.name.equalsIgnoreCase(name.strip())).findFirst();
    }
}
