package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;

/** How much Fishing Speed counts on each island. More than that does nothing there. */
@Experimental
public record FishingCaps(Map<String, Long> caps) {
    private static final String ELSE = "else";
    private static final String VALUE = "(?<value>\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d{1,9}(?:\\.\\d+)?)";
    private static final String ICON = "[^\\s\\d+-]?";

    /** Source: live recording 2026-12-14 (Your Stats Breakdown); VERIFIED */
    public static final TextPattern CAP = TextPattern.of("menu.fishing.speed_cap",
            "\\s*(?<place>[A-Z][A-Za-z' ]{1,40}) cap: " + VALUE + ICON + "\\s*",
            "The Hub cap: 100\uE00C", "Backwater Bayou cap: 200\uE00C", "Lotus Atoll cap: 250\uE00C",
            "Crimson Isle cap: 350\uE00C", "The Hub cap: 100");
    /** Source: live recording 2026-12-14 (Your Stats Breakdown); VERIFIED */
    public static final TextPattern CAP_ELSE = TextPattern.of("menu.fishing.speed_cap_else",
            "\\s*The cap is " + VALUE + ICON + "\\s+everywhere else!",
            "The cap is 300\uE00C everywhere else!", "The cap is 300 everywhere else!");

    /** As of the live recording of 2026-12-14. The menu replaces them when Hypixel changes one. */
    public static final FishingCaps KNOWN = new FishingCaps(Map.of("hub", 100L, "backwater_bayou", 200L,
            "lotus_atoll", 250L, "crimson_isle", 350L, ELSE, 300L));

    public FishingCaps {
        caps = Map.copyOf(caps);
        if (!caps.containsKey(ELSE)) throw new IllegalArgumentException("no cap for the other islands");
    }

    /** The caps in the lore of the Fishing Speed tile of Your Stats Breakdown. Empty for any other lore. */
    public static Optional<FishingCaps> read(List<String> lore) {
        var caps = new TreeMap<String, Long>();
        for (String line : lore) {
            Matcher rest = CAP_ELSE.compiled().matcher(line);
            if (rest.matches()) caps.put(ELSE, number(rest));
            Matcher place = CAP.compiled().matcher(line);
            if (place.matches()) caps.put(key(place.group("place").strip().replace(' ', '_')), number(place));
        }
        return caps.containsKey(ELSE) && caps.values().stream().allMatch(cap -> cap > 0)
                ? Optional.of(new FishingCaps(caps)) : Optional.empty();
    }

    /** @param island our id or the live mode */
    public long on(String island) {
        return caps.getOrDefault(key(island), caps.get(ELSE));
    }

    /** Above this it does nothing on any island. */
    public long highest() {
        return caps.values().stream().mapToLong(Long::longValue).max().orElseThrow();
    }

    /** The menu says "The Hub", our id is {@code hub}; ours is {@code the_park}, the menu might drop the word. */
    private static String key(String place) {
        String id = Islands.id(place).toLowerCase(Locale.ROOT);
        return id.startsWith("the_") ? id.substring(4) : id;
    }

    private static long number(Matcher line) {
        return (long) Double.parseDouble(line.group("value").replace(",", ""));
    }
}
