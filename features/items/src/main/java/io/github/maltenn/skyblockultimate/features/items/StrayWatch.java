package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.RabbitPatterns.*;

/** Only a visible replacement in the same menu is evidence of an escape. */
final class StrayWatch {
    sealed interface Event {}
    record Seen(int slot, boolean golden, String kind) implements Event {}
    record Caught(int slot, String rabbit, String kind, long chocolate, String goldenKind) implements Event {}
    record Escaped(int slot, boolean golden) implements Event {}

    private final Map<Integer, Seen> active = new HashMap<>();
    private final Map<Integer, Long> missing = new HashMap<>();
    private final Set<Integer> caught = new HashSet<>();

    void reset() {
        active.clear();
        missing.clear();
        caught.clear();
    }

    static Seen stray(MenuItem item) {
        if (!head(item)) return null;
        if (STRAY.compiled().matcher(item.name()).matches()) return new Seen(item.slot(), false, "normal");
        var match = STRAY_GOLDEN.compiled().matcher(item.name());
        if (!match.matches()) return null;
        String kind = match.group("kind").strip().toLowerCase(Locale.ROOT).replace(' ', '_');
        return new Seen(item.slot(), true, kind);
    }

    private static boolean head(MenuItem item) {
        return item.slot() >= 0 && item.slot() <= 26 && item.slot() != 13
                && item.itemId().equals("minecraft:player_head");
    }

    List<Event> update(List<MenuItem> items, OptionalDouble rate, long now) {
        var events = new ArrayList<>(expire(now));
        for (var item : items) {
            int slot = item.slot();
            if (slot < 0 || slot > 26 || slot == 13) continue;
            var before = active.get(slot);
            var name = STRAY_CAUGHT.compiled().matcher(item.name());
            if (head(item) && name.matches()) {
                if (caught.add(slot)) events.add(reward(item, name.group("rabbit"), before, rate.orElse(0)));
                active.remove(slot);
                missing.remove(slot);
                continue;
            }
            caught.remove(slot);
            var next = stray(item);
            if (next != null) {
                missing.remove(slot);
                if (!next.equals(before)) {
                    active.put(slot, next);
                    events.add(next);
                }
            } else if (before != null) {
                missing.putIfAbsent(slot, now);
            }
        }
        return events;
    }

    List<Event> expire(long now) {
        if (missing.isEmpty()) return List.of();
        var events = new ArrayList<Event>();
        var it = missing.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (now - entry.getValue() < 1000) continue;
            int slot = entry.getKey();
            events.add(new Escaped(slot, active.remove(slot).golden()));
            it.remove();
        }
        return events;
    }

    private static Caught reward(MenuItem item, String rabbit, Seen before, double rate) {
        var lore = joined(item.lore());
        String kind = before != null && before.golden() ? before.kind() : "";
        long amount = 0;
        boolean known = false;
        for (var pattern : List.of(STRAY_FISH, STRAY_DORADO, STRAY_HOARD, STRAY_GOLDEN_CLICK,
                STRAY_GOLDEN_REWARD, STRAY_REWARD)) {
            var match = pattern.compiled().matcher(lore);
            if (!match.matches()) continue;
            known = true;
            if (pattern != STRAY_HOARD && pattern != STRAY_GOLDEN_CLICK && match.group("amount") != null) {
                try {
                    amount = ChocolateRead.number(match.group("amount"));
                } catch (NumberFormatException overflow) {
                    known = false;
                }
            }
            if (kind.isEmpty()) {
                if (pattern == STRAY_DORADO) kind = "dorado";
                if (pattern == STRAY_HOARD) kind = "stampede";
                if (pattern == STRAY_GOLDEN_CLICK) kind = "golden_click";
                if (pattern == STRAY_GOLDEN_REWARD) {
                    double seconds = rate > 0 ? amount / rate : 0;
                    kind = seconds >= 475.2 && seconds <= 484.8 ? "jackpot"
                            : seconds >= 1485 && seconds <= 1515 ? "mountain" : "golden";
                }
            }
            break;
        }
        if (!known) System.getLogger(StrayWatch.class.getName()).log(System.Logger.Level.DEBUG,
                "Unknown reward in factory slot {0}", item.slot());
        if (kind.isEmpty() && rabbit.equals("Golden Rabbit")) kind = "golden";
        return new Caught(item.slot(), rabbit, kind.isEmpty() ? "normal" : kind, amount, kind);
    }
}
