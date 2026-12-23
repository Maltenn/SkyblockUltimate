package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.RelayPatterns;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** One menu. A candidate sound must recur on different chips before we trust its order. */
final class RelayPuzzle {
    private final SortedSet<Integer> chips = new TreeSet<>();
    private final Map<String, Map<Integer, Float>> readings = new LinkedHashMap<>();
    private final Set<String> heard = new HashSet<>();
    private MenuClick pending;
    private String instrument;
    private String established;
    private int played;
    private boolean done;

    void update(Menu menu) {
        if (done) return;
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                if (RelayPatterns.DONE.compiled().matcher(line).matches()) {
                    done = true;
                    pending = null;
                    readings.clear();
                    return;
                }
                if (RelayPatterns.HEAR.compiled().matcher(line).matches()) chips.add(item.slot());
            }
        }
    }

    boolean done() { return done; }

    boolean click(MenuClick click) {
        pending = null;
        if (done || !chips.contains(click.slot())) return false;
        if (click.button() == 0) {
            var order = order();
            if (order.size() == 4 && played < 4 && order.get(played) == click.slot()) played++;
            else played = 0;
            return false;
        }
        if (click.button() != 1) return false;
        played = 0;
        pending = click;
        established = instrument;
        heard.clear();
        return true;
    }

    boolean sound(SoundHeard sound, Vec3 feet) {
        if (pending == null || sound.relative() || !(sound.pitch() > 0) || !Float.isFinite(sound.pitch())
                || sound.atMillis() < pending.atMillis() || sound.atMillis() - pending.atMillis() > 500
                || !(feet.distanceTo(sound.position()) < 2)
                || heard.size() >= 8 || !heard.add(sound.id())) return false;

        // Keep competing candidates until one id has a strict lead across chips.
        // Evict singletons first, so even a long noisy session can recover on a retry.
        if (readings.size() >= 32 && !readings.containsKey(sound.id())) {
            var victim = readings.entrySet().stream().filter(e -> !e.getKey().equals(established))
                    .min(Comparator.comparingInt(e -> e.getValue().size()));
            victim.ifPresent(e -> readings.remove(e.getKey()));
        }
        var pitches = readings.computeIfAbsent(sound.id(), ignored -> new HashMap<>());
        pitches.put(pending.slot(), sound.pitch());
        int best = 1;
        instrument = null;
        for (var candidate : readings.entrySet()) {
            int support = candidate.getValue().size();
            if (support > best) {
                instrument = candidate.getKey();
                best = support;
            } else if (support == best) {
                instrument = null;
            }
        }
        // A later noisy click cannot displace an already ranked pair on a tie.
        if (established != null && readings.get(established).size() == best) instrument = established;
        return true;
    }

    private List<Integer> order() {
        if (instrument == null) return List.of();
        var pitches = readings.get(instrument);
        return pitches.keySet().stream().sorted(Comparator.<Integer>comparingDouble(pitches::get)
                .thenComparingInt(Integer::intValue)).toList();
    }

    Map<Integer, SlotDecoration> marks() {
        if (done || chips.size() > 4) return Map.of();
        var order = order();
        var marks = new HashMap<Integer, SlotDecoration>();
        int next = -1;
        if (order.size() == 4) {
            if (played < 4) next = order.get(played);
        } else {
            for (int slot : chips) {
                if (instrument == null ? readings.values().stream().noneMatch(m -> m.containsKey(slot))
                        : !order.contains(slot)) {
                    next = slot;
                    break;
                }
            }
            if (next < 0 && instrument == null && !chips.isEmpty()) next = chips.first();
        }
        for (int slot : chips) {
            int rank = order.indexOf(slot);
            if (rank < 0 && slot != next) continue;
            marks.put(slot, new SlotDecoration(Optional.of(rank < 0 ? "Hear" : "#" + (rank + 1)), 0xFFFFFF,
                    slot == next ? OptionalInt.of(0x805AAEFF) : OptionalInt.empty()));
        }
        return marks;
    }
}
