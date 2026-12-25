package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Whether a feast is on, from the calendar and the mayor's or minister's perk alone.
 *
 * @param start its first second, which also tells one feast from the next
 */
record FeastSeason(boolean grand, long start, long end) {
    /** Source: docs/game/guides/events-calendar.md (community wiki). The steps of the Grand Feast past 250 are not listed. */
    private static final List<Long> STEPS = List.of(5L, 25L, 75L, 150L, 250L);

    /** The rare crop of each crop's season. Names from SkyHanni RareCropTracker.kt, crops from the community wiki. */
    private static final Map<String, String> INGREDIENTS = Map.ofEntries(
            Map.entry("Cornucopia", "Wheat"), Map.entry("Carrot Zest", "Carrot"), Map.entry("Deepfries", "Potato"),
            Map.entry("Aggourdian", "Pumpkin"), Map.entry("Cane Knot", "Sugar Cane"),
            Map.entry("Melon Juice", "Melon"), Map.entry("Cactus Flower", "Cactus"),
            Map.entry("Designer Coffee Beans", "Cocoa Beans"), Map.entry("Feastfungus", "Mushroom"),
            Map.entry("Botroot", "Nether Wart"), Map.entry("Salted Sunflower Seeds", "Sunflower"),
            Map.entry("Crystalized Moonlight", "Moonflower"), Map.entry("Floral Gelatin", "Wild Rose"));

    static Optional<FeastSeason> at(Instant now, Optional<Election.Snapshot> election) {
        if (election.filter(FeastSeason::grand).isPresent()) {
            var term = Election.Term.at(now);
            return Optional.of(new FeastSeason(true, term.start().getEpochSecond(), term.end().getEpochSecond()));
        }
        var window = SkyblockEvent.HARVEST_FEAST.current(now);
        return window.start().isAfter(now) ? Optional.empty()
                : Optional.of(new FeastSeason(false, window.start().getEpochSecond(), window.end().getEpochSecond()));
    }

    /** Jerry lists the perks of other mayors, but never brings the Grand Feast (docs/game/islands-events-mayors.md). */
    private static boolean grand(Election.Snapshot election) {
        if (election.name().equalsIgnoreCase("Jerry")) return false;
        return election.perks().stream().anyMatch(perk -> perk.name().equals("Grand Feast"))
                || election.minister().filter(minister -> minister.perk().name().equals("Grand Feast")).isPresent();
    }

    String title() {
        return grand ? "Grand Feast" : "Harvest Feast";
    }

    static Optional<String> cropOf(String ingredient) {
        return Optional.ofNullable(INGREDIENTS.get(ingredient));
    }

    /** The next step of the stew, 0 past the last one known. */
    static long step(long seasoning) {
        return STEPS.stream().filter(step -> step > seasoning).findFirst().orElse(0L);
    }
}
