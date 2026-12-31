package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/** One target in a tracker namespace, e.g. rng.slayer.zombie or a future rng.dungeon.f7. */
@Experimental
public record RngMeter(String drop, String itemId, long xp, long goal, long gained, long samples) {
    public static final RngMeter EMPTY = new RngMeter("", "", 0, 0, 0, 0);

    /** A selection confirmed since combat.slayer started, withdrawn when it stops. */
    public static ValueKey<RngMeter> current(String type) {
        return ValueKey.of("slayer.rng.current." + type, RngMeter.class);
    }

    /** The collection log calls a book SMITE;6, the recipe book calls it ENCHANTMENT_SMITE_6. */
    private static String product(String id) {
        int split = id.lastIndexOf(';');
        if (split < 0 || id.contains("_RUNE;")) return id;
        return "ENCHANTMENT_" + id.substring(0, split) + "_" + id.substring(split + 1);
    }

    /** A generic menu icon carries no specific product id. Never override a specific id with a name. */
    public boolean chosen(String id, String name) {
        String specific = switch (itemId) {
            case "ENCHANTED_BOOK", "RUNE", "UNIQUE_RUNE", "ATTRIBUTE_SHARD" -> "";
            default -> itemId;
        };
        if (!specific.isBlank()) return product(specific).equals(product(id));
        if (drop.isBlank()) return false;
        String plain = ProductNames.withoutIcon(drop.strip());
        return plain.equalsIgnoreCase(ProductNames.withoutIcon(name.strip()))
                || ProductNames.find(plain, product(id)::equals).isPresent();
    }

    public static RngMeter load(Tracker tracker) {
        return new RngMeter(tracker.label("drop").orElse(""), tracker.label("item").orElse(""),
                (long) tracker.total("xp"), (long) tracker.total("goal"),
                (long) tracker.total("gained"), (long) tracker.total("samples"));
    }

    public void save(Tracker tracker) {
        tracker.setLabel("drop", drop);
        tracker.setLabel("item", itemId);
        tracker.add("xp", xp - tracker.total("xp"));
        tracker.add("goal", goal - tracker.total("goal"));
        tracker.add("gained", gained - tracker.total("gained"));
        tracker.add("samples", samples - tracker.total("samples"));
    }

    public RngMeter select(String name, String id, long stored, long required) {
        return new RngMeter(name, id, stored, required, gained, samples);
    }

    /** Nothing is selected. What one boss gives is still known. */
    public RngMeter unselected() {
        return new RngMeter("", "", xp, 0, gained, samples);
    }

    public RngMeter afterBoss(long stored, boolean baselineKnown) {
        // A reset, duplicate line or capped last kill isn't a measurement of XP per boss.
        boolean sample = baselineKnown && stored > xp && (goal == 0 || stored < goal);
        // The last boss alone: a tier gives up to five times the tier below, so an average over old bosses is wrong
        // for a long time after a change of tier, of mayor or of the party.
        return new RngMeter(drop, itemId, stored, goal, sample ? stored - xp : gained, sample ? 1 : samples);
    }

    public double percent() {
        return goal > 0 ? Math.min(100, 100.0 * xp / goal) : 0;
    }

    public long bossesLeft() {
        if (goal > 0 && xp >= goal) {
            return 0;
        }
        return goal > 0 && gained > 0 && samples > 0
                ? (long) Math.ceil((goal - xp) * (double) samples / gained) : -1;
    }
}
