package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.features.fishing.AreaCatalog.Area;
import io.github.maltenn.skyblockultimate.features.fishing.AreaCatalog.Drop;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.StringJoiner;

/** One profile-aware tracker handle per area. All denominators use lifetime counters. */
record AreaBook(Tracker tracker) {
    record Rows(String since, boolean warning, String drops, String hint) {}

    long caught(Area area, Species species, int count) {
        tracker.add("catches", count);
        tracker.add(species.counter(), count);
        long interval = 0;
        for (String key : area.tracked()) {
            tracker.add("since." + key, count);
            if (key.equals(species.key())) {
                interval = since(key);
                tracker.replace("since." + key, 0);
                tracker.setLabel("last", key);
            }
        }
        for (Drop drop : area.drops()) {
            if (drop.eligible(species.key())) tracker.add("drop_since." + drop.key(), count);
        }
        return interval;
    }

    long dropped(Area area, Drop drop, int count) {
        if (!area.key().equals(drop.area())) throw new IllegalArgumentException("Wrong area for " + drop.key());
        long interval = dropSince(drop);
        tracker.add("drop." + drop.key(), count);
        tracker.replace("drop_since." + drop.key(), 0);
        return interval;
    }

    /** Items without an NPC price, where only that would count. */
    void unpriced(long items) {
        tracker.add("npc_unpriced", items);
    }

    boolean partial() {
        return tracker.session("npc_unpriced") > 0;
    }

    void coins(long delta) {
        if (delta > 0) tracker.add("coins", delta);
    }

    /** Bait and other things used here; negative when some of it came back. */
    void spent(long delta) {
        tracker.add("coins", -delta);
    }

    long since(String key) {
        return Math.round(tracker.total("since." + key));
    }

    long dropSince(Drop drop) {
        return Math.round(tracker.total("drop_since." + drop.key()));
    }

    Optional<Species> last() {
        return tracker.label("last").flatMap(SeaCreatureCatalog::byKey);
    }

    OptionalDouble average(String key) {
        double count = tracker.total("species." + key);
        return count < 1 ? OptionalDouble.empty() : OptionalDouble.of(tracker.total("catches") / count);
    }

    boolean dry(String key, long factor) {
        return tracker.total("species." + key) >= 3 && since(key) >= average(key).orElseThrow() * factor / 100;
    }

    private double sources(Drop drop) {
        return tracker.total(drop.source().equals("*") ? "catches" : "species." + drop.source());
    }

    OptionalDouble rate(Drop drop) {
        double eligible = sources(drop);
        return eligible == 0 ? OptionalDouble.empty() : OptionalDouble.of(tracker.total("drop." + drop.key()) / eligible);
    }

    private String summary(Drop drop) {
        long count = Math.round(tracker.total("drop." + drop.key()));
        String item = drop.item().equals("Radioactive Vial") ? "Vial" : drop.item();
        String chance = drop.chance() < 0 ? "" : " · " + BigDecimal.valueOf(drop.chance()).stripTrailingZeros().toPlainString() + "% chance";
        OptionalDouble rate = rate(drop);
        long dry = dropSince(drop);
        String observed = "none in " + dry;
        if (count > 0 && rate.isPresent()) {
            double ratio = rate.getAsDouble();
            observed = ratio > 1 ? Math.round(100 * ratio) + "%" : "1 in " + Math.round(1 / ratio);
            if (dry > 0) observed += " · none in " + dry;
        }
        return item + " ×" + count + " · " + observed + chance;
    }

    Rows rows(Area area, long factor) {
        var text = new StringJoiner(" · ");
        boolean warning = false;
        for (String key : area.tracked()) {
            if (area.seasonal().contains(key) && tracker.total("species." + key) == 0) continue;
            String name = SeaCreatureCatalog.byKey(key).orElseThrow().name();
            text.add((key.equals("lord_jawbus") ? "Jawbus" : name) + " " + since(key));
            warning |= dry(key, factor);
        }
        String drops = area.drops().stream().max(Comparator.comparingDouble(this::sources))
                .map(this::summary).orElse("");
        String hint = last().map(s -> "Last " + s.name() + " · " + Math.round(tracker.total(s.counter())) + " caught"
                + " · 1 per " + Math.round(average(s.key()).orElse(0)) + " "
                + Plural.of(Math.round(average(s.key()).orElse(0)), "catch", "catches")).orElse("");
        // Water without rare creatures of its own only counts catches.
        if (text.length() == 0 && tracker.total("catches") == 0) hint = "Counts start with your next catch";
        return new Rows(text.toString(), warning, drops, hint);
    }
}
