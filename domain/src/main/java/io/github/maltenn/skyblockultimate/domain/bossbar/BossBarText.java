package io.github.maltenn.skyblockultimate.domain.bossbar;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * Splits a boss bar's name into a short name and its value: Hypixel's
 * {@code PASSIVE EVENT 2X POWDER RUNNING FOR 06:34} becomes {@code 2x Powder} and {@code 6:34}.
 * A name we do not know keeps Hypixel's words and has no value.
 */
public final class BossBarText {
    /** Source: SkyHanni MiningEventsApi.kt (bossbarFallback of the passive events); OBSERVED */
    public static final TextPattern PASSIVE = TextPattern.of("bossbar.passive_event",
            "PASSIVE EVENT (?<event>.+?) RUNNING FOR (?<time>\\d{1,2}(?::\\d{2}){1,2})",
            "PASSIVE EVENT 2X POWDER RUNNING FOR 06:34", "PASSIVE EVENT BETTER TOGETHER RUNNING FOR 12:01",
            "PASSIVE EVENT GONE WITH THE WIND RUNNING FOR 00:09");
    /** Source: SkyHanni MiningEventsApi.kt (bossbarFallback of the events with a place); OBSERVED */
    public static final TextPattern PLACED = TextPattern.of("bossbar.event",
            "EVENT (?<event>.+?) ACTIVE IN (?<place>.+?) (?:for|FOR) (?<time>\\d{1,2}(?::\\d{2}){1,2})",
            "EVENT GOBLIN RAID ACTIVE IN GOBLIN BURROWS for 02:00", "EVENT RAFFLE ACTIVE IN DIVAN'S GATEWAY for 01:06",
            "EVENT MITHRIL GOURMAND ACTIVE IN GOBLIN BURROWS for 09:46");
    private static final Set<String> SMALL = Set.of("with", "the", "of", "in", "and");

    private BossBarText() {
    }

    /** What to show: {@code value} is empty when the name carries none. */
    public record Shown(String name, String value) {
    }

    public static void register(PatternCatalog catalog) {
        catalog.observed("SkyHanni MiningEventsApi.kt", PASSIVE, PLACED);
    }

    public static Shown read(PatternCatalog catalog, String name) {
        String text = CleanText.clean(name).strip();
        Matcher passive = catalog.compiled(PASSIVE).matcher(text);
        if (passive.matches()) {
            return new Shown(words(passive.group("event")), time(passive.group("time")));
        }
        Matcher placed = catalog.compiled(PLACED).matcher(text);
        if (placed.matches()) {
            return new Shown(words(placed.group("event")) + ", " + words(placed.group("place")), time(placed.group("time")));
        }
        return new Shown(text, "");
    }

    /** Capitals to a name: {@code GONE WITH THE WIND} to {@code Gone with the Wind}. */
    private static String words(String capitals) {
        StringBuilder out = new StringBuilder();
        for (String word : capitals.strip().toLowerCase(Locale.ROOT).split(" +")) {
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(!out.isEmpty() && SMALL.contains(word) ? word
                    : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return out.toString();
    }

    private static String time(String clock) {
        return clock.length() > 4 && clock.startsWith("0") ? clock.substring(1) : clock;
    }
}
