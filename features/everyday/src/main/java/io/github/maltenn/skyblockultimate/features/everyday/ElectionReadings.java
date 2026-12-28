package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Election.Candidate;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

final class ElectionReadings {
    /**
     * Source: live recordings 2026-12-14 and 2026-12-17, Skyblocker ElectionWidget.java; VERIFIED.
     * The form without a bar (the last example) is not recorded.
     */
    private static final TextPattern VOTE = TextPattern.anchored("tab.election.vote", "%",
            "(?<name>[A-Za-z]+):?\\s+(?:\\|+\\s*)?\\(?(?<percent>\\d{1,3}(?:\\.\\d+)?)%\\)?",
            "Cole: |||||||||| (61%)", "Diana: |||||||||| (26%)", "Marina: |||||||||| (7%)", "Cole: 52.5%");
    /** Source: SkyHanni ElectionApi.kt; OBSERVED */
    private static final TextPattern HEAD = TextPattern.of("menu.calendar.jerry_head",
            "(?:Mayor )?Jerry", "Mayor Jerry", "Jerry");
    /** Source: no reference; UNVERIFIED */
    private static final TextPattern ROTATION = TextPattern.of("menu.calendar.jerry_mayor",
            "(?:Perkpocalypse|Current Mayor|Active Mayor|Current Perks): (?:Mayor )?(?<name>[A-Za-z]+)",
            "Perkpocalypse: Marina", "Current Mayor: Paul");
    /** Source: SkyHanni ElectionApi.kt; OBSERVED */
    private static final TextPattern SECTION = TextPattern.of("menu.calendar.jerry_perks",
            "Perkpocalypse Perks:", "Perkpocalypse Perks:");
    // Calendar lore can identify the borrowed mayor by a perk instead of naming them. Perk names: SkyHanni MayorData.kt;
    // Frenzied Growth: notes of patch 0.28.
    static final Map<String, List<String>> BORROWED = Map.of(
            "Aatrox", List.of("SLASHED Pricing", "Slayer XP Buff", "Pathfinder"),
            "Cole", List.of("Prospection", "Mining XP Buff", "Mining Fiesta", "Molten Forge"),
            "Diana", List.of("Huntress' Intuition", "Mythological Ritual", "Pet XP Buff", "Frenzied Growth", "Sharing is Caring"),
            "Diaz", List.of("Volume Trading", "Shopping Spree", "Stock Exchange", "Long Term Investment"),
            "Finnegan", List.of("Grand Feast", "GOATed", "Blooming Business", "Pest Eradicator"),
            "Foxy", List.of("Sweet Benevolence", "A Time for Giving", "Chivalrous Carnival",
                    "Extra Event (Mining)", "Extra Event (Fishing)", "Extra Event (Spooky)"),
            "Marina", List.of("Fishing XP Buff", "Luck of the Sea 2.0", "Fishing Festival", "Double Trouble"),
            "Paul", List.of("Marauder", "EZPZ", "Benediction"));

    private ElectionReadings() {}

    record Share(String name, double percent) {
        String display() {
            return String.format(Locale.ROOT, "%s %.1f%%", name, percent);
        }
    }

    static List<Share> leaders(List<Candidate> candidates, Optional<TabWidget> tab) {
        return ranking(candidates, tab).stream().limit(2).toList();
    }

    /** Every candidate with a known share, the largest first. */
    static List<Share> ranking(List<Candidate> candidates, Optional<TabWidget> tab) {
        Map<String, Double> shares = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        double total = candidates.stream().mapToDouble(Candidate::votes).sum();
        if (total > 0) {
            for (Candidate candidate : candidates) {
                shares.put(candidate.name(), candidate.votes() * 100.0 / total);
            }
        }
        for (String line : tab.map(TabWidget::lines).orElse(List.of())) {
            var match = VOTE.compiled().matcher(line.strip());
            if (match.matches()) {
                double percent = Double.parseDouble(match.group("percent"));
                if (percent <= 100) {
                    shares.put(match.group("name"), percent);
                }
            }
        }
        return shares.entrySet().stream().map(e -> new Share(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingDouble(Share::percent).reversed()).toList();
    }

    /**
     * What the candidate in second place would bring as minister: one perk, and with Diaz's Long Term Investment a
     * place on the next ballot with all of them. Empty while not known, and when a special candidate leads or is
     * second: then there is no minister. Empty too while second place shares its number with the first or the third:
     * the tab list rounds to whole percent, and who is second is not known then.
     * docs/game/guides/mayors.md, "Every mayor, perk by perk" and "Special mayors".
     *
     * @param leaders the {@link #ranking}, or its first two
     */
    static String second(List<Share> leaders, List<Candidate> ballot) {
        if (leaders.size() < 2 || !BORROWED.containsKey(leaders.getFirst().name())
                || !BORROWED.containsKey(leaders.get(1).name())) return "";
        double share = leaders.get(1).percent();
        if (share == leaders.getFirst().percent() || leaders.size() > 2 && share == leaders.get(2).percent()) return "";
        var first = candidate(ballot, leaders.getFirst().name());
        var perk = candidate(ballot, leaders.get(1).name()).flatMap(Candidate::asMinister);
        if (first.isEmpty() || perk.isEmpty()) return "";
        boolean again = first.get().perks().stream().anyMatch(p -> p.named("Long Term Investment"));
        return perk.get().name() + (again ? ", stands again" : "");
    }

    private static Optional<Candidate> candidate(List<Candidate> ballot, String name) {
        return ballot.stream().filter(c -> c.name().equalsIgnoreCase(name)).findFirst();
    }

    static Optional<String> borrowed(Menu menu) {
        if (!menu.type().equals("calendar")) {
            return Optional.empty();
        }
        for (var item : menu.items()) {
            if (!HEAD.compiled().matcher(item.name().strip()).matches()) {
                continue;
            }
            boolean section = false;
            for (String raw : item.lore()) {
                String line = raw.strip();
                var match = ROTATION.compiled().matcher(line);
                if (match.matches() && BORROWED.containsKey(match.group("name"))) {
                    return Optional.of(match.group("name"));
                }
                if (section) {
                    for (var entry : BORROWED.entrySet()) {
                        if (entry.getValue().stream().anyMatch(line::equalsIgnoreCase)) {
                            return Optional.of(entry.getKey());
                        }
                    }
                }
                section |= SECTION.compiled().matcher(line).matches();
            }
        }
        return Optional.empty();
    }
}
