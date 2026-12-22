package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

final class BaitSackState {
    interface Store {
        Optional<String> get(String key);
        void set(String key, String value);
    }

    private final Store store;
    private boolean changed;

    BaitSackState(Store store) {
        this.store = store;
    }

    static Optional<Boolean> toggle(List<String> lore, Function<TextPattern, Pattern> compiled) {
        if (lore.isEmpty()) return Optional.empty();
        for (var line : lore) {
            var action = compiled.apply(ReadyPatterns.ACTION).matcher(line);
            if (action.matches()) return Optional.of(action.group("action").equals("disable"));
        }
        return Optional.of(false);
    }

    Optional<Boolean> state() {
        return store.get("bait_sack").map("on"::equals);
    }

    boolean changed() {
        return changed;
    }

    void chat(boolean on, Instant now) { record(on, now); }
    void menu(boolean on, Instant now) { record(on, now); }
    void used(Instant now) { record(true, now); }

    private void record(boolean on, Instant now) {
        changed = false;
        long seconds = now.getEpochSecond();
        if (seconds < store.get("bait_sack_at").flatMap(SavedNumbers::whole).orElse(Long.MIN_VALUE)) return;
        changed = !state().equals(Optional.of(on));
        if (changed) store.set("bait_sack", on ? "on" : "off");
        store.set("bait_sack_at", Long.toString(seconds));
    }
}
