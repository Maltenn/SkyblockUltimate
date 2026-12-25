package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.TreeMap;

/** The player's Fishing Speed against the island's cap. Without a reading that fits the gear it knows nothing. */
final class SpeedCap {
    /** Extreme weather gives 50 and a hotspot 15. Both pass, so only more than that is the player's gear. */
    static final long SLACK = 70;
    static final long MENU_AGE = 600_000;
    static final long GEAR_SETTLES = 5_000;
    private static final String ELSE = "else";
    // Live recording 2026-12-14, Your Stats Breakdown. The menu replaces them when Hypixel changes one.
    private static final Map<String, Long> CAPS = Map.of("hub", 100L, "backwater_bayou", 200L,
            "lotus_atoll", 250L, "crimson_isle", 350L, ELSE, 300L);

    record Tip(long speed, long cap) {
        long over() { return speed - cap; }
    }

    private final BaitSackState.Store store;
    private OptionalLong tab = OptionalLong.empty();
    private String rod = "";
    private String armor = "";
    private String pet;
    private long gearAt;

    SpeedCap(BaitSackState.Store store) {
        this.store = store;
    }

    /** @param rod identity of the rod in hand, empty for anything else */
    void gear(String rod, String armor, long now) {
        if (rod.equals(this.rod) && armor.equals(this.armor)) return;
        this.rod = rod;
        this.armor = armor;
        gearAt = now;
    }

    /** Another pet changes the stat: an older menu reading is void and the tab list needs a moment. */
    void pet(String name, long now) {
        if (name.equals(pet)) return;
        if (pet != null) {
            gearAt = now;
            store.set("speed_read", "");
        }
        pet = name;
    }

    void tab(Optional<TabWidget> stats) {
        tab = OptionalLong.empty();
        if (stats.isEmpty()) return;
        for (String line : stats.get().lines()) {
            var speed = value(SpeedPatterns.TAB, line);
            if (speed.isPresent()) tab = speed;
        }
    }

    /** Reads the total and the caps from Stats & Equipment or the breakdown behind it. */
    void menu(Menu menu, long now) {
        if (!menu.title().contains("Stats")) return;
        long speed = -1;
        for (var item : menu.items()) {
            var named = value(SpeedPatterns.TOTAL, item.name());
            speed = Math.max(speed, named.orElse(-1));
            var caps = new TreeMap<String, Long>();
            for (String line : item.lore()) {
                speed = Math.max(speed, value(SpeedPatterns.TOTAL, line).orElse(-1));
                if (named.isEmpty()) continue;
                // The sum before any cap, should the shown total ever stop at it.
                speed = Math.max(speed, value(SpeedPatterns.FLAT, line).orElse(-1));
                value(SpeedPatterns.CAP_ELSE, line).ifPresent(cap -> caps.put(ELSE, cap));
                var place = SpeedPatterns.CAP.compiled().matcher(line);
                if (place.matches()) caps.put(key(place.group("place").strip().replace(' ', '_')), number(place.group("value")));
            }
            if (caps.containsKey(ELSE) && caps.values().stream().allMatch(cap -> cap > 0)) save(caps);
        }
        if (speed >= 0) store.set("speed_read", speed + "|" + now + "|" + rod + "|" + armor);
    }

    Optional<Tip> over(String island, long now) {
        var speed = speed(now);
        if (speed.isEmpty()) return Optional.empty();
        var tip = new Tip(speed.getAsLong(), cap(island));
        return tip.over() < SLACK ? Optional.empty() : Optional.of(tip);
    }

    /** Once per island, and again only when clearly more goes to waste. */
    boolean tell(String island, Tip tip) {
        String key = "speed_told." + key(island);
        var told = store.get(key).flatMap(SavedNumbers::whole);
        if (told.isPresent() && tip.over() < told.get() + SLACK) return false;
        store.set(key, Long.toString(tip.over()));
        return true;
    }

    long cap(String island) {
        var caps = saved();
        return caps.getOrDefault(key(island), caps.get(ELSE));
    }

    private OptionalLong speed(long now) {
        if (tab.isPresent() && now - gearAt >= GEAR_SETTLES) return tab;
        String[] read = store.get("speed_read").orElse("").split("\\|", -1);
        if (read.length != 4) return OptionalLong.empty();
        var speed = SavedNumbers.whole(read[0]);
        var at = SavedNumbers.whole(read[1]);
        // Read without a rod in hand the total is only too low, so it still proves the waste.
        boolean fits = (read[2].isEmpty() || read[2].equals(rod)) && read[3].equals(armor);
        return speed.isPresent() && at.isPresent() && fits && now - at.get() < MENU_AGE
                ? OptionalLong.of(speed.get()) : OptionalLong.empty();
    }

    private void save(Map<String, Long> caps) {
        var text = new StringBuilder();
        caps.forEach((place, cap) -> text.append(text.isEmpty() ? "" : ",").append(place).append('=').append(cap));
        if (!store.get("speed_caps").equals(Optional.of(text.toString()))) store.set("speed_caps", text.toString());
    }

    private Map<String, Long> saved() {
        var caps = new TreeMap<String, Long>();
        for (String entry : store.get("speed_caps").orElse("").split(",")) {
            int equals = entry.indexOf('=');
            if (equals > 0) SavedNumbers.whole(entry.substring(equals + 1))
                    .ifPresent(cap -> caps.put(entry.substring(0, equals), cap));
        }
        return caps.containsKey(ELSE) ? caps : CAPS;
    }

    /** The menu says "The Hub", our id is {@code hub}; ours is {@code the_park}, the menu might drop the word. */
    private static String key(String place) {
        String id = Islands.id(place).toLowerCase(Locale.ROOT);
        return id.startsWith("the_") ? id.substring(4) : id;
    }

    private static OptionalLong value(TextPattern pattern, String line) {
        var match = pattern.compiled().matcher(line);
        return match.matches() ? OptionalLong.of(number(match.group("value"))) : OptionalLong.empty();
    }

    private static long number(String text) {
        return (long) Double.parseDouble(text.replace(",", ""));
    }
}
