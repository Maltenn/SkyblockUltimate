package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds.Luck;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.CollectionCatalog.Mob;
import io.github.maltenn.skyblockultimate.features.everyday.CollectionCatalog.Slot;
import java.util.*;

/**
 * What the rate of a slot in the collection log means for this player (docs/drop-chances.md): their chance, how many
 * kills that is, and for a drop without an RNG meter how many players would have it after the same kills.
 */
public final class CollectionOdds {
    private final Values values;
    private final Settings settings;
    private final Trackers trackers;

    public CollectionOdds(Values values, Settings settings, Trackers trackers) {
        this.values = values;
        this.settings = settings;
        this.trackers = trackers;
    }

    /** What a slot says for the pointer: what the drop asks for, then {@link #lines}. */
    public List<String> all(String key) {
        String from = CollectionCatalog.bundled().slot(key).map(this::from).orElse("");
        if (from.isEmpty()) return lines(key);
        var all = new ArrayList<String>(List.of(from));
        all.addAll(lines(key));
        return all;
    }

    private PlayerProgress progress() { return values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE); }

    private String from(Slot slot) { return DropOdds.from(slot.item().mobs().stream().map(Mob::name).toList(), progress()); }

    /** Lines for a slot of {@link CollectionView}, by {@code <source id>/<item id>}. Empty where nothing honest can be said. */
    public List<String> lines(String key) {
        var slot = CollectionCatalog.bundled().slot(key).orElse(null);
        if (slot == null || !settings.get(DropOdds.SHOWN)) return List.of();
        var mobs = slot.item().mobs();
        var lucks = lucks(slot);
        if (lucks.equals(Set.of(Luck.IGNORED))) return List.of("Magic Find does not help here");
        var meter = mobs.stream().flatMap(mob -> DropOdds.meter(values, mob.name(), slot.item().id(), slot.item().name()).stream())
                .findFirst();
        if (!known(lucks)) return meter.stream().toList();
        var find = values.get(MagicFind.TOTAL);
        if (find.isEmpty()) {
            String prompt = "Open your stats once for your own chance";
            return meter.map(line -> List.of(prompt, line)).orElse(List.of(prompt));
        }
        double low = lowest(mobs), high = highest(mobs);
        var lines = new ArrayList<String>();
        lines.add(DropOdds.yours(low, high, find.get()));
        String milestones = low == high ? DropOdds.milestones(DropOdds.chance(low, find.get()), "kills") : "";
        if (!milestones.isEmpty()) lines.add(milestones);
        if (lucks.contains(Luck.METER)) {
            lines.add(meter.orElse(DropOdds.METER_EXCLUDED));
        } else if (values.get(CollectionView.VIEW).stream().noneMatch(view -> obtained(view, slot))) {
            var luck = luck(slot, find.get());
            String now = DropOdds.byNow(luck.kills(), luck.none());
            if (!now.isEmpty()) lines.add(now);
        }
        return List.copyOf(lines);
    }

    /** {@code 1 in 195}, with the player's Magic Find where it counts and is known. */
    String rate(Slot slot) {
        var mobs = slot.item().mobs();
        // A chance the player does not have yet is no chance.
        if (!mobs.isEmpty() && mobs.stream().allMatch(mob -> DropOdds.locked(mob.name(), progress()))) {
            return DropOdds.needs(mobs.getFirst().name(), progress());
        }
        var find = values.get(MagicFind.TOTAL);
        if (find.isPresent() && settings.get(DropOdds.SHOWN) && known(lucks(slot))) {
            return "About " + DropOdds.range(lowest(slot.item().mobs()), highest(slot.item().mobs()), find.get());
        }
        return slot.item().oneIn().map(n -> "1 in " + CollectionBanner.number(n)).orElse("");
    }

    /** How many players in a hundred would have it after the player's kills, -1 when nobody can say. */
    int byNow(Slot slot) {
        var find = values.get(MagicFind.TOTAL);
        if (find.isEmpty() || !settings.get(DropOdds.SHOWN) || !lucks(slot).equals(Set.of(Luck.MAGIC_FIND))) return -1;
        var luck = luck(slot, find.get());
        return DropOdds.byNow(luck.kills(), luck.none()).isEmpty() ? -1 : (int) Math.min(99, Math.round(100 * (1 - luck.none())));
    }

    private record Kills(long kills, double none) {}

    /** The kills counted of each mob that drops it. Two of one name with two chances cannot be told apart: none counted. */
    private Kills luck(Slot slot, double find) {
        var tracker = trackers.tracker(DropOdds.KILLS);
        var chances = new HashMap<String, Double>();
        for (Mob mob : slot.item().mobs()) {
            Double other = chances.put(DropOdds.counter(mob.name()), mob.chance());
            if (other != null && other != mob.chance()) return new Kills(0, 1);
        }
        long kills = 0;
        double none = 1;
        for (var mob : chances.entrySet()) {
            long n = Math.round(tracker.total(mob.getKey()));
            kills += n;
            none *= DropOdds.none(DropOdds.chance(mob.getValue(), find), n);
        }
        return new Kills(kills, none);
    }

    private static Set<Luck> lucks(Slot slot) {
        var lucks = EnumSet.noneOf(Luck.class);
        for (Mob mob : slot.item().mobs()) lucks.add(DropOdds.luck(mob.name(), mob.place(), slot.item().id()));
        return lucks;
    }

    private static boolean known(Set<Luck> lucks) {
        return !lucks.isEmpty() && !lucks.contains(Luck.IGNORED) && !lucks.contains(Luck.UNKNOWN);
    }

    private static double lowest(List<Mob> mobs) {
        return mobs.stream().mapToDouble(Mob::chance).min().orElse(0);
    }

    private static double highest(List<Mob> mobs) {
        return mobs.stream().mapToDouble(Mob::chance).max().orElse(0);
    }

    private static boolean obtained(CollectionView view, Slot slot) {
        for (var tab : view.tabs()) {
            for (var source : tab.sources()) {
                if (!source.id().equals(slot.source().id())) continue;
                for (var item : source.items()) if (item.id().equals(slot.item().id())) return item.obtained();
            }
        }
        return false;
    }
}
