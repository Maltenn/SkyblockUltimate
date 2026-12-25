package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

final class VisitorStay {
    final String name;
    private final Map<String, VisitorOffer.Item> largest = new LinkedHashMap<>();
    private VisitorOffer last;
    private final Map<String, Long> bonuses = new HashMap<>();
    OptionalLong lastOpen = OptionalLong.empty();

    VisitorStay(String name) {
        this.name = name;
    }

    void observe(VisitorOffer offer, Menu menu, long now) {
        lastOpen = OptionalLong.of(now);
        last = offer;
        for (var item : offer.requests()) {
            largest.merge(item.name(), item, (a, b) -> a.count() > b.count() ? a : b);
        }
        bonuses.clear();
        for (var button : menu.items()) {
            if (!VisitorOffer.ACCEPT.compiled().matcher(button.name()).matches()) continue;
            boolean paying = false;
            for (String raw : button.lore()) {
                String line = raw.strip();
                if (!paying) {
                    paying = VisitorOffer.REWARDS.compiled().matcher(line).matches();
                    continue;
                }
                if (line.isEmpty()) continue;
                var match = VisitorLogPatterns.BONUS.compiled().matcher(line);
                if (!match.matches()) {
                    // Copper and item rewards sit between the bonuses. VisitorOffer already
                    // excluded footer text from its list of item rewards; anything else ends the list.
                    String plain = VisitorOffer.uncharm(line);
                    if (VisitorOffer.BRASS.compiled().matcher(plain).matches()
                            || VisitorOffer.BONUS.compiled().matcher(plain).matches()
                            || offer.rewards().stream().anyMatch(item -> line.contains(item.name()))) continue;
                    break;
                }
                String key = switch (match.group("kind").toLowerCase(Locale.ROOT)) {
                    case "garden experience" -> "garden_xp";
                    case "farming xp", "farming experience" -> "farming_xp";
                    case "mithril powder" -> "mithril";
                    case "gemstone powder" -> "gemstone";
                    case "pelt" -> "pelts";
                    default -> match.group("kind").toLowerCase(Locale.ROOT);
                };
                GardenTab.number(match.group("amount")).ifPresent(n -> bonuses.merge(key, n, Long::sum));
            }
        }
    }

    Map<String, Long> bonuses() {
        return Map.copyOf(bonuses);
    }

    Optional<VisitorOffer> offer() {
        return last == null ? Optional.empty() : Optional.of(new VisitorOffer(name,
                List.copyOf(largest.values()), last.rewards(), last.brass()));
    }
}
