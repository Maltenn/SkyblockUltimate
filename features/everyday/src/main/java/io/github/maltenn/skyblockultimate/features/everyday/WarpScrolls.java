package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** The travel scroll behind each {@code /warp} name. */
final class WarpScrolls {
    /** Source: SkyHanni BurrowWarpHelper.kt and ForagingTutorialQuest.kt; OBSERVED */
    static final TextPattern REFUSED = TextPattern.anchored("everyday.warp_alias.refused", "fast travel destination",
            "You haven't unlocked this fast travel destination!", "You haven't unlocked this fast travel destination!");
    static final List<TextPattern> ALL = List.of(REFUSED);
    private static final Map<String, Scroll> ROWS = load();

    record Scroll(String itemId, String place, List<String> needs) {
        /** {@code Crypts needs its Travel Scroll: 1.2M · MVP+}. */
        String line(OptionalDouble price) {
            boolean soulbound = needs.contains("soulbound");
            var text = new StringBuilder(place).append(" needs its Travel Scroll");
            String separator = ": ";
            if (soulbound) {
                text.append(separator).append("a reward, not for sale");
                separator = " \u00b7 ";
            } else if (price.orElse(0) > 0) {
                text.append(separator).append(Format.shortNumber(Math.round(price.getAsDouble())));
                separator = " \u00b7 ";
            }
            for (String need : needs) {
                if (need.equals("soulbound")) continue;
                text.append(separator).append(need);
                separator = " \u00b7 ";
            }
            return text.toString();
        }
    }

    private WarpScrolls() {}

    /** The scroll of a sent command: {@code warp crypt}. */
    static Optional<Scroll> of(String command) {
        String[] words = command.strip().toLowerCase(Locale.ROOT).split("\\s+");
        return words.length == 2 && words[0].equals("warp") ? Optional.ofNullable(ROWS.get(words[1])) : Optional.empty();
    }

    static Map<String, Scroll> rows() { return ROWS; }

    private static Map<String, Scroll> load() {
        var rows = new HashMap<String, Scroll>();
        try (var in = WarpScrolls.class.getResourceAsStream("/data/everyday/warp_scrolls.csv")) {
            if (in == null) return Map.of();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().skip(2).toList()) {
                String[] fields = line.split(",", -1);
                if (fields.length != 4) continue;
                var scroll = new Scroll(fields[1], fields[2],
                        fields[3].isEmpty() ? List.of() : List.of(fields[3].split(" \\+ ")));
                for (String name : fields[0].split(" ")) rows.put(name, scroll);
            }
        } catch (IOException e) {
            return Map.of();
        }
        return Map.copyOf(rows);
    }
}
