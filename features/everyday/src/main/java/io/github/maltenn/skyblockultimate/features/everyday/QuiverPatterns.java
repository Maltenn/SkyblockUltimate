package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Optional;
import java.util.stream.Stream;

final class QuiverPatterns {
    private static final String TYPE = "(?<type>(?:[A-Za-z][A-Za-z '-]{0,48} )?Arrow)";
    private static final String COUNT = "(?<count>[0-9]{1,4}|[0-9],[0-9]{3})";
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern NAME = TextPattern.of("quiver.name", TYPE, "Flint Arrow");
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern ACTIVE = TextPattern.of("quiver.active", "Active Arrow: " + TYPE + " \\(" + COUNT + "\\)",
            "Active Arrow: Flint Arrow (2880)", "Active Arrow: Flint Arrow (1,234)");
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern LEFT = TextPattern.of("quiver.remaining", "Arrows Remaining: " + COUNT,
            "Arrows Remaining: 1,327");
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern SELECT = TextPattern.anchored("quiver.select", "selected arrow",
            "You set your selected arrow type to " + TYPE + "!", "You set your selected arrow type to Flint Arrow!");
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern FORGE = TextPattern.anchored("quiver.forge", "Jax forged",
            "Jax forged " + TYPE + " x" + COUNT + "(?: for [0-9,]+ Coins)?!", "Jax forged Flint Arrow x386 for 1,930 Coins!",
            "Jax forged Flint Arrow x386!");
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern ADD = TextPattern.anchored("quiver.add", "to your quiver",
            "You've added " + TYPE + " x" + COUNT + " to your quiver!", "You've added Flint Arrow x42 to your quiver!");
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern FILL = TextPattern.anchored("quiver.fill", "filled your quiver",
            "You filled your quiver with " + COUNT + " extra arrows!", "You filled your quiver with 1,253 extra arrows!");
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern CLEAR = TextPattern.anchored("quiver.clear", "quiver",
            "Cleared your quiver!|Your quiver is now completely empty!",
            "Cleared your quiver!", "Your quiver is now completely empty!");
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern RESET = TextPattern.anchored("quiver.reset", "favorite arrow",
            "Your favorite arrow has been reset!", "Your favorite arrow has been reset!");
    /** Source: SkyHanni QuiverApi.kt; OBSERVED */
    static final TextPattern OUT = TextPattern.anchored("quiver.out", "QUIVER!",
            "QUIVER! You have run out of " + TYPE + "s?!", "QUIVER! You have run out of Flint Arrows!");
    /** Source: Skyblocker QuiverWarning.java; OBSERVED */
    static final TextPattern LOW = TextPattern.anchored("quiver.server_low", "left in your Quiver",
            "You only have " + COUNT + " Arrows left in your Quiver!",
            "You only have 50 Arrows left in your Quiver!", "You only have 10 Arrows left in your Quiver!");
    /** Source: Skyblocker QuiverWarning.java; OBSERVED */
    static final TextPattern EMPTY = TextPattern.anchored("quiver.server_empty", "left in your Quiver",
            "You don't have any more Arrows left in your Quiver!", "You don't have any more Arrows left in your Quiver!");

    record Reading(String type, long count) { }

    static Optional<Reading> read(SkyblockItem item, String selected) {
        Long fallback = null;
        for (String line : item.lore()) {
            var active = ACTIVE.compiled().matcher(line.strip());
            if (active.matches()) return Optional.of(new Reading(active.group("type"), number(active.group("count"))));
            var left = LEFT.compiled().matcher(line.strip());
            if (left.matches() && item.attribute("quiver_arrow").isPresent()) fallback = number(left.group("count"));
        }
        if (fallback == null) return Optional.empty();
        String type = Stream.concat(Stream.of(item.name()), item.lore().stream()).map(String::strip)
                .filter(name -> NAME.compiled().matcher(name).matches()).findFirst().orElse(selected);
        return Optional.of(new Reading(type.isEmpty() ? "Arrow" : type, fallback));
    }

    private static long number(String raw) {
        return Long.parseLong(raw.replace(",", ""));
    }

    private QuiverPatterns() { }
}
