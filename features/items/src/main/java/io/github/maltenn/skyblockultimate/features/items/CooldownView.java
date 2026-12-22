package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.Entry;
import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/** Project the tracker's ordered snapshot onto one item. Active timers take priority over a flash. */
record CooldownView(AbilityCooldowns state, Entry next, long now, String readyName, Options options) {
    static final long SOON_MILLIS = 3000;
    static final long READY_MILLIS = 1500;
    static final int TINT_ARGB = 0x40FF5555;
    static final CooldownView EMPTY = new CooldownView(null, null, 0, null, null);

    record Options(boolean bar, boolean text, boolean tint, boolean tooltip, boolean flash,
                   long minimum, int cooling, int soon, int ready) {
        boolean accepts(Entry entry) {
            return !entry.itemId().isEmpty() && entry.readyMillis() - entry.startedMillis() >= minimum;
        }
    }

    static CooldownView of(AbilityCooldowns state, String id, long now, Map<String, Long> justReady,
                           Map<String, String> names, Options options) {
        if (id.isEmpty()) return EMPTY;
        var entries = state.entries();
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (id.equals(entry.itemId()) && entry.readyMillis() > now && options.accepts(entry)) {
                return new CooldownView(state, entry, now, null, options);
            }
        }
        Long ended = justReady.get(id);
        if (options.flash && ended != null && now >= ended && now - ended < READY_MILLIS) {
            return new CooldownView(state, null, now, names.get(id), options);
        }
        return EMPTY;
    }

    /** When a time shown on a slot changes next, or {@link Long#MAX_VALUE} with nothing recovering. */
    static long nextText(AbilityCooldowns state, long now, Options options) {
        long next = Long.MAX_VALUE;
        var entries = state.entries();
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            long left = entry.readyMillis() - now;
            if (left <= 0 || !options.accepts(entry)) continue;
            // Above a minute the text counts minutes, and the once-a-second refresh of all marks is enough.
            next = Math.min(next, now + (left > 60_000 ? left - 60_000 : (left - 1) % 1000 + 1));
        }
        return next;
    }

    Optional<ItemBar> bar() {
        if (this == EMPTY || !options.bar) return Optional.empty();
        if (next == null) return Optional.of(new ItemBar(1, options.ready));
        float fill = (float) (now - next.startedMillis()) / (next.readyMillis() - next.startedMillis());
        int rgb = next.readyMillis() - now <= SOON_MILLIS ? options.soon : options.cooling;
        return Optional.of(new ItemBar(Math.clamp(fill, 0f, 1f), rgb));
    }

    Optional<SlotDecoration> slot() {
        if (next == null || (!options.text && !options.tint)) return Optional.empty();
        long left = next.readyMillis() - now;
        return Optional.of(new SlotDecoration(options.text ? Optional.of(CooldownText.left(left)) : Optional.empty(),
                left <= SOON_MILLIS ? SlotText.RED : SlotText.GOLD,
                options.tint ? OptionalInt.of(TINT_ARGB) : OptionalInt.empty()));
    }

    List<TooltipLine> tooltip() {
        if (this == EMPTY || !options.tooltip) return List.of();
        if (next == null) return List.of(new TooltipLine(readyName + ": ready", TooltipLine.GREEN));
        List<TooltipLine> lines = new ArrayList<>();
        for (Entry entry : state.entries()) {
            if (next.itemId().equals(entry.itemId()) && entry.readyMillis() > now && options.accepts(entry)) {
                lines.add(new TooltipLine(entry.ability() + ": ready in "
                        + CooldownText.left(entry.readyMillis() - now), TooltipLine.GOLD));
            }
        }
        return List.copyOf(lines);
    }
}
