package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SummonRoster {
    record Summon(int tagId, String name, long health, long max, Vec3 position) {
        double fraction() { return max == 0 ? 0 : (double) health / max; }
        long percent() { return Math.round(fraction() * 100); }
        String summary() { return name + " " + percent() + "%"; }
        Tone tone() {
            return fraction() > .5 ? Tone.SUCCESS : fraction() >= .25 ? Tone.WARNING : Tone.DANGER;
        }
    }

    record Gone(int tagId, String name, long max, Vec3 lastPosition, double distance, boolean wasValuable,
                long vanishedAt) {}
    record Read(List<Summon> live, List<Gone> gone) {}
    enum Reason { DIED, DESPAWNED, RECALLED, LOST }

    private static final Read EMPTY = new Read(List.of(), List.of());

    private record Seen(Summon summon, double distance, boolean valuable) {}

    private Map<Integer, Seen> previous = Map.of();
    private final Map<Integer, Gone> pending = new HashMap<>();
    private long minimum;
    private Set<String> names = Set.of();

    void criteria(long health, Set<String> filters) {
        minimum = health;
        names = filters;
    }

    boolean valuable(Summon summon) {
        String name = summon.name.toLowerCase(Locale.ROOT);
        return summon.max >= minimum && (names.isEmpty() || names.stream().anyMatch(name::contains));
    }

    void clear() {
        previous = Map.of();
        pending.clear();
    }

    Read update(List<NameTag> tags, String self, Vec3 player, long now) {
        if (self.isEmpty()) {
            clear();
            return EMPTY;
        }
        Map<Integer, Seen> next = new HashMap<>();
        for (NameTag tag : tags) {
            if (!tag.text().contains("'s ")) continue;
            var match = SummonPatterns.TAG.compiled().matcher(tag.text());
            if (!match.matches() || !self.equalsIgnoreCase(match.group("owner"))) continue;
            int id = tag.id();
            String name = match.group("name");
            long health = number(match.group("health"));
            // The tag of a dead summon stays for about a second at 0. It is gone, not weak.
            if (health <= 0) continue;
            long max = Math.max(health, number(match.group("max")));
            Seen old = previous.get(id);
            Gone missing = pending.remove(id);
            if (old != null && old.summon.name.equals(name)) max = Math.max(max, old.summon.max);
            if (missing != null && missing.name.equals(name)) max = Math.max(max, missing.max);
            Summon summon = new Summon(id, name, health, max, tag.position());
            next.put(id, new Seen(summon, player.distanceTo(tag.position()), valuable(summon)));
        }
        if (next.isEmpty() && previous.isEmpty() && pending.isEmpty()) return EMPTY;
        for (Seen seen : previous.values()) {
            Summon s = seen.summon;
            if (!next.containsKey(s.tagId)) {
                pending.put(s.tagId, new Gone(s.tagId, s.name, s.max, s.position,
                        seen.distance, seen.valuable, now));
            }
        }
        previous = next;
        List<Gone> gone = new ArrayList<>();
        pending.values().removeIf(p -> {
            if (now - p.vanishedAt < 1000) return false;
            gone.add(p);
            return true;
        });
        return new Read(next.values().stream().map(Seen::summon)
                .sorted(Comparator.comparingDouble(Summon::fraction).thenComparingInt(Summon::tagId)).toList(), gone);
    }

    static Reason classify(Gone gone, long despawn, long recall, long now, long range) {
        // Anchor the lookback to disappearance so the grace period cannot age out an earlier line.
        long latest = Math.max(despawn, recall);
        if (latest >= 0 && latest <= now && latest >= gone.vanishedAt - 2000) {
            return recall > despawn ? Reason.RECALLED : Reason.DESPAWNED;
        }
        return gone.distance <= range ? Reason.DIED : Reason.LOST;
    }

    private static long number(String raw) {
        if (raw == null) return 0;
        String value = raw.replace(",", "");
        if (value.isEmpty()) return -1;
        int scale = switch (Character.toLowerCase(value.charAt(value.length() - 1))) {
            case 'k' -> 1000;
            case 'm' -> 1_000_000;
            case 'b' -> 1_000_000_000;
            default -> 1;
        };
        try {
            return Math.round(Double.parseDouble(scale == 1 ? value : value.substring(0, value.length() - 1)) * scale);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
