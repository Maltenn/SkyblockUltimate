package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class CatchLines {
    record Hit(Species species, boolean inline) {}
    private record Entry(Species species, String anchor, Pattern pattern) {}

    static final Span TWO = new Span("2× ", 0xFFFF55, true);
    private static final Span CAUGHT = new Span("Caught ", 0xAAAAAA, false);
    private final List<Entry> entries;
    // Every chat line is asked, on the client thread. One matcher each.
    private final Matcher hook;
    private final Matcher alternate;
    private final Pattern loot;
    private final Pattern trophy;

    CatchLines(Function<TextPattern, Pattern> compiled) {
        entries = SeaCreatureCatalog.all().stream().map(species -> {
            var key = SeaCreatureSpecies.PATTERNS.get(species);
            return new Entry(species, key.anchor().orElseThrow(), compiled.apply(key));
        }).toList();
        hook = compiled.apply(SeaCreatureSpecies.DOUBLE_HOOK).matcher("");
        alternate = compiled.apply(SeaCreatureSpecies.DOUBLE_HOOK_ALT).matcher("");
        loot = compiled.apply(FishingPatterns.CATCH);
        trophy = compiled.apply(FishingTracker.TROPHY);
    }

    Optional<Hit> creature(String line) {
        if (line.length() > 200) return Optional.empty();
        for (var entry : entries) {
            if (!line.contains(entry.anchor())) continue;
            var match = entry.pattern().matcher(line);
            if (match.matches()) return Optional.of(new Hit(entry.species(), match.group("double") != null));
        }
        return Optional.empty();
    }

    boolean doubleHook(String line) {
        return hook.reset(line).matches() || alternate.reset(line).matches();
    }

    boolean cancels(String line) {
        return trophy.matcher(line).matches() || (loot.matcher(line).matches() && creature(line).isEmpty());
    }

    static List<Span> spans(Species species, boolean doubled) {
        int rgb = Rarity.valueOf(species.rarity().toUpperCase(Locale.ROOT)).rgb();
        var name = new Span(species.name(), rgb, species.rare());
        return doubled ? List.of(CAUGHT, TWO, name) : List.of(CAUGHT, name);
    }

    static String hover(String original, String standalone) {
        return standalone == null ? original : standalone + "\n" + original;
    }
}
