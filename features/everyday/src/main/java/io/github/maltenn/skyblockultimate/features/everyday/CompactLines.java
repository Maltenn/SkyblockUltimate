package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

final class CompactLines {
    record Milestone(int from, int to) {}

    private final Pattern splashed;
    private final Pattern gained;
    private final Pattern title;
    private final Pattern border;
    private final Pattern player;
    private final Pattern milestone;
    private final List<Pattern> coinKeys;

    CompactLines(Function<TextPattern, Pattern> resolve) {
        splashed = resolve.apply(CompactPatterns.POTION_SPLASHED_BY);
        gained = resolve.apply(EffectPatterns.GAINED);
        title = resolve.apply(CompactPatterns.BESTIARY_TITLE);
        border = resolve.apply(CompactPatterns.BESTIARY_BORDER);
        player = resolve.apply(CompactPatterns.PLAYER_LINE);
        milestone = resolve.apply(CompactPatterns.BESTIARY_MILESTONE);
        coinKeys = CompactPatterns.COINS.stream().map(resolve).toList();
    }

    Optional<List<Span>> potion(String line) {
        return potion(line, true);
    }

    Optional<List<Span>> potion(String line, boolean showPlayer) {
        var match = splashed.matcher(line);
        boolean splash = match.matches();
        if (!splash) {
            match = gained.matcher(line);
            if (!match.matches()) return Optional.empty();
        }
        var spans = new ArrayList<Span>();
        spans.add(new Span("Potion ", 0x55FF55, true));
        spans.add(new Span(match.group("name"), 0xFFFFFF, false));
        if (splash && showPlayer) spans.add(new Span(" by " + match.group("player"), 0xAAAAAA, false));
        if (match.group("time") != null) spans.add(new Span(" · " + match.group("time"), 0xAAAAAA, false));
        return Optional.of(List.copyOf(spans));
    }

    Optional<String> bestiaryTitle(String line) {
        return title.matcher(line).matches()
                ? Optional.of(line.trim()) : Optional.empty();
    }

    boolean border(String line) {
        return border.matcher(line).matches();
    }

    boolean player(String line) {
        return player.matcher(line).matches();
    }

    Optional<Milestone> milestone(String line) {
        var match = milestone.matcher(line);
        if (!match.matches()) return Optional.empty();
        return Optional.of(new Milestone(Integer.parseInt(match.group("from")), Integer.parseInt(match.group("to"))));
    }

    Optional<List<Span>> coins(String line, long min) {
        for (var key : coinKeys) {
            var match = key.matcher(line);
            if (!match.matches()) continue;
            double amount;
            try {
                amount = Double.parseDouble(match.group("amount").replace(",", ""));
            } catch (NumberFormatException invalid) {
                return Optional.empty();
            }
            if (!Double.isFinite(amount) || amount < min) return Optional.empty();
            return Optional.of(List.of(
                    new Span(line.substring(0, match.start("amount")), 0xFFFFFF, false),
                    new Span(Format.shortNumber(amount), 0xFFAA00, false),
                    new Span(line.substring(match.end("amount")), 0xFFFFFF, false)));
        }
        return Optional.empty();
    }
}
