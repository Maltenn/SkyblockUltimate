package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.domain.text.FactoryCatalog;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.LevelTasksPatterns;
import io.github.maltenn.skyblockultimate.domain.actionbar.ActionBarState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.menu.ProgressState;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which catalogue patterns a recording contains: the evidence that moves a pattern from
 * {@link Confidence#OBSERVED} or {@link Confidence#UNVERIFIED} to {@link Confidence#VERIFIED}.
 *
 * <p>Each pattern is tried against the texts of its own kind, by key prefix: {@code sidebar.}
 * against sidebar lines, {@code tab.} against tab-list entries and widget names, {@code menu.}
 * against menu titles, {@code chat.} against chat lines. Texts are cleaned the way the readers
 * clean them.
 */
public final class PatternCoverage {
    private final Map<Id, Integer> hits = new LinkedHashMap<>();
    private final Map<Id, PatternCatalog.Entry> entries = new LinkedHashMap<>();

    private PatternCoverage() {
    }

    public static PatternCoverage of(PatternCatalog catalog, List<Recording> recordings) {
        Set<String> titles = new LinkedHashSet<>();
        Set<String> sidebar = new LinkedHashSet<>();
        Set<String> tab = new LinkedHashSet<>();
        Set<String> menus = new LinkedHashSet<>();
        Set<String> factoryNames = new LinkedHashSet<>();
        Set<String> factoryLore = new LinkedHashSet<>();
        Set<String> progressLore = new LinkedHashSet<>();
        Set<String> taskNames = new LinkedHashSet<>();
        Set<String> taskLore = new LinkedHashSet<>();
        Set<String> chat = new LinkedHashSet<>();
        Set<String> actionBar = new LinkedHashSet<>();
        for (Recording recording : recordings) {
            int factory = -1;
            int progress = -1;
            int tasks = -1;
            for (TimedFact timed : recording.facts()) {
                switch (timed.fact()) {
                    case Facts.Scoreboard board -> {
                        titles.add(clean(board.title()));
                        board.lines().forEach(line -> sidebar.add(clean(line)));
                    }
                    case Facts.TabList list -> list.entries().forEach(entry -> {
                        String text = clean(entry);
                        tab.add(text);
                        int colon = text.indexOf(':');
                        if (colon > 0) {
                            tab.add(text.substring(0, colon).strip());
                        }
                    });
                    case Facts.MenuOpened opened -> {
                        String title = clean(opened.title());
                        menus.add(title);
                        factory = FactoryCatalog.matches(catalog, title)
                                ? opened.containerId() : -1;
                        progress = MenuTypes.recognise(catalog, title)
                                .filter(m -> ProgressState.TYPES.contains(m.type())).isPresent() ? opened.containerId() : -1;
                        tasks = catalog.compiled(LevelTasksPatterns.TITLE).matcher(title).matches()
                                ? opened.containerId() : -1;
                    }
                    case Facts.MenuClosed ignored -> factory = -1;
                    case Facts.MenuContents contents -> {
                        if (contents.containerId() == progress) {
                            for (var item : contents.items()) item.lore().forEach(line -> progressLore.add(clean(line)));
                        }
                        if (contents.containerId() == tasks) {
                            for (var item : contents.items()) {
                                taskNames.add(clean(item.name()));
                                item.lore().forEach(line -> taskLore.add(clean(line)));
                            }
                        }
                        if (contents.containerId() != factory) continue;
                        for (var item : contents.items()) {
                            factoryNames.add(clean(item.name()));
                            var lines = item.lore().stream().map(PatternCoverage::clean).filter(s -> !s.isBlank()).toList();
                            factoryLore.addAll(lines);
                            factoryLore.add(String.join(" ", lines));
                        }
                    }
                    case Facts.Chat line -> {
                        if (!line.actionBar()) {
                            chat.add(line.text().plain());
                        } else {
                            actionBar.addAll(ActionBarState.segments(line.text().plain()));
                        }
                    }
                    default -> {
                    }
                }
            }
        }
        titles.addAll(sidebar);
        PatternCoverage coverage = new PatternCoverage();
        for (PatternCatalog.Entry entry : catalog.entries()) {
            String key = entry.declared().key().value();
            Set<String> texts = key.equals("sidebar.profile_mode") ? titles
                    : key.startsWith("sidebar.") ? sidebar
                    : key.startsWith("tab.") ? tab
                    : key.startsWith("menu.chocolate_factory.") ? factoryNames
                    : key.startsWith("lore.chocolate_factory.") ? factoryLore
                    : key.startsWith("lore.progress.") ? progressLore
                    : key.equals("menu.everyday.food_summary") || key.equals("menu.everyday.food_next") ? taskNames
                    : key.startsWith("lore.everyday.level_") || key.equals("lore.everyday.food_xp") ? taskLore
                    : key.startsWith("menu.") ? menus
                    : key.startsWith("chat.") ? chat
                    : key.startsWith("actionbar.") ? actionBar
                    : Set.of();
            int count = 0;
            for (String text : texts) {
                if (catalog.compiled(entry.declared()).matcher(text).matches()) {
                    count++;
                }
            }
            coverage.hits.put(entry.declared().key(), count);
            coverage.entries.put(entry.declared().key(), entry);
        }
        return coverage;
    }

    private static String clean(GameText text) {
        return CleanText.clean(text.plain()).strip();
    }

    /** Number of distinct texts in the recordings that the pattern matched. */
    public int hits(Id key) {
        return hits.getOrDefault(key, 0);
    }

    /** Patterns marked verified that no recording contains: a claim without evidence. */
    public List<Id> verifiedWithoutEvidence() {
        List<Id> keys = new ArrayList<>();
        entries.forEach((key, entry) -> {
            if (entry.confidence() == Confidence.VERIFIED && hits(key) == 0) {
                keys.add(key);
            }
        });
        return keys;
    }

    /** Patterns not yet marked verified that the recordings do contain: ready to be marked. */
    public List<Id> readyToVerify() {
        List<Id> keys = new ArrayList<>();
        entries.forEach((key, entry) -> {
            if (entry.confidence() != Confidence.VERIFIED && hits(key) > 0) {
                keys.add(key);
            }
        });
        return keys;
    }

    /** A plain-text report, one pattern per line. */
    public String report() {
        StringBuilder out = new StringBuilder();
        entries.forEach((key, entry) -> out.append(String.format(java.util.Locale.ROOT, "%-34s %-10s %4d hits%n",
                key, entry.confidence(), hits(key))));
        return out.toString();
    }
}
