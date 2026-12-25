package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;

/** Tab and sidebar weather lines. Only {@link #LINE} has a reference; the rest is provisional until we have recordings. */
final class WeatherPatterns {
    private static final String TIME = "(?<time>\\d{1,5}:[0-5]\\d|\\d{1,5}[hms](?: *\\d{1,5}[ms]){0,2})";
    private static final String WEATHER = "(?<name>Rain|Thunderstorm|Tropical Rain|Blizzard|Clear|Thunder)"
            + "(?: \\(?(?<intensity>IV|I{1,3}|V|[1-5]|Light|Moderate|Heavy|Severe)\\)?)?";
    // Every event name Feesh knows (WeatherEventTypes.kt), longest first so "Thunderstorm" wins over "Thunder".
    private static final String EVENT = "(?<name>Thunderstorm|Tropical Rain|Acid Rain|Blossoming|Hellstorm|Snowstorm"
            + "|Voidstorm|Wispfall|Blizzard|Blooming|Moonfall|Rockfall|Ashfall|Thunder|Breeze|Mist|Rain|Smog)";
    /**
     * One tab list line per weather event, anywhere in the tab list: "in" marks an upcoming event, "for" or no
     * prefix a running one; Hypixel appends an icon. Source: live recording ("Rain: in 29m"), Feesh WeatherTimer.kt; VERIFIED
     */
    static final TextPattern LINE = TextPattern.of("tab.weather.line",
            EVENT + ": +(?:(?<prefix>in|for) +)?" + TIME + "(?: +left)?(?:\\s*[^\\p{L}\\d\\s].*)?",
            "Thunderstorm: in 7m", "Tropical Rain: in 2m 30s", "Tropical Rain: for 1m 0s", "Tropical Rain: for 5s",
            "Rain: 1m 24s", "Thunder: in 38m", "Thunder: in 2m 30s", "Thunder: 2m 30s left", "Blizzard: 10m 50s",
            "Blizzard: 0s", "Tropical Rain: for 1m 0s \u2602", "Rain: in 37m \ue09a");
    /** The Park while it is dry. Source: Feesh WeatherTimer.kt; OBSERVED */
    static final TextPattern NONE = TextPattern.of("tab.weather.none", "Rain: +No rain!", "Rain: No rain!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern WIDGET = TextPattern.of("tab.weather.widget", "(?i)Weather(?: Forecast)?",
            "Weather", "Weather Forecast");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern CURRENT = TextPattern.of("tab.weather.current",
            "(?i)(?:Current: *)?" + WEATHER + "(?:(?: *[:-] *| +)" + TIME + ")?",
            "Thunderstorm II: 4m 12s", "Tropical Rain (Heavy) - 12m 3s", "Clear");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ENDS = TextPattern.of("tab.weather.ends",
            "(?i)(?:Ends In|Remaining|Time Left): *" + TIME, "Ends In: 4m 12s", "Remaining: 18:40");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern NEXT = TextPattern.of("tab.weather.next",
            "(?i)Next: *" + WEATHER + " in " + TIME, "Next: Blizzard III in 22m", "Next: Clear in 3m 5s");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern CYCLE = TextPattern.of("sidebar.weather.cycle",
            "(?i)(?:[^\\p{L}\\d\\s] *)?(?<name>Rain|Thunder(?:storm)?): *" + TIME,
            "Rain: 12m 34s", "☂ Thunder: 3m 2s");

    record Next(String type, String name, Optional<Integer> intensity, long seconds) {}

    record Reading(String type, String name, Optional<Integer> intensity, Optional<Long> secondsLeft,
                   List<Next> forecasts) {
        Optional<Next> next() {
            return forecasts.stream().findFirst();
        }
    }

    private WeatherPatterns() {}

    static String display(String type) {
        StringBuilder result = new StringBuilder();
        for (String word : type.split("_")) {
            if (word.isEmpty()) continue;
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return result.toString();
    }

    private static String type(Matcher match) {
        String id = match.group("name").toLowerCase(Locale.ROOT).replace(' ', '_');
        return id.equals("thunder") ? "thunderstorm" : id;
    }

    private static Optional<Integer> intensity(Matcher match) {
        return Optional.ofNullable(match.group("intensity")).map(token -> switch (token.toLowerCase(Locale.ROOT)) {
            case "i", "1", "light" -> 1;
            case "ii", "2", "moderate" -> 2;
            case "iii", "3", "heavy" -> 3;
            case "iv", "4", "severe" -> 4;
            default -> 5;
        });
    }

    private static long seconds(Matcher match) {
        return EffectPatterns.seconds(match.group("time").toLowerCase(Locale.ROOT));
    }

    static boolean inline(String raw) {
        String line = raw.strip();
        return LINE.compiled().matcher(line).matches() || NONE.compiled().matcher(line).matches();
    }

    static boolean candidate(String raw) {
        if (raw.length() > 160) return false;
        String line = raw.strip();
        return inline(line) || CURRENT.compiled().matcher(line).matches() || ENDS.compiled().matcher(line).matches()
                || NEXT.compiled().matcher(line).matches() || CYCLE.compiled().matcher(line).matches();
    }

    static Optional<Reading> read(List<String> lines) {
        String current = null;
        Optional<Integer> level = Optional.empty();
        Long left = null;
        boolean none = false;
        List<Next> next = new ArrayList<>();
        for (String raw : lines) {
            if (raw == null || raw.length() > 160) continue;
            String line = raw.strip();
            Matcher match = LINE.compiled().matcher(line);
            if (match.matches()) {
                if ("in".equals(match.group("prefix"))) {
                    if (next.size() < 3) {
                        String id = type(match);
                        next.add(new Next(id, display(id), Optional.empty(), seconds(match)));
                    }
                } else if (current == null) {
                    current = type(match);
                    left = seconds(match);
                }
                continue;
            }
            if (NONE.compiled().matcher(line).matches()) {
                none = true;
                continue;
            }
            match = CURRENT.compiled().matcher(line);
            if (current == null && match.matches()) {
                current = type(match);
                level = intensity(match);
                if (match.group("time") != null) left = seconds(match);
            } else if ((match = ENDS.compiled().matcher(line)).matches()) {
                left = seconds(match);
            } else if (next.size() < 3 && (match = NEXT.compiled().matcher(line)).matches()) {
                String id = type(match);
                next.add(new Next(id, display(id), intensity(match), seconds(match)));
            } else if (current == null && (match = CYCLE.compiled().matcher(line)).matches()) {
                current = type(match);
                left = seconds(match);
            }
        }
        // Only upcoming events listed: the sky is clear until the first one starts.
        if (current == null && (none || !next.isEmpty())) current = "clear";
        if (current == null) return Optional.empty();
        next.sort(java.util.Comparator.comparingLong(Next::seconds));
        if (left == null && !next.isEmpty()) left = next.getFirst().seconds();
        return Optional.of(new Reading(current, display(current), level, Optional.ofNullable(left), List.copyOf(next)));
    }
}
