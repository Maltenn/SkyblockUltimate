package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.CorpsePatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Consumes one matched chat line at a time. Only a header consumes a pending Resourceful proc. */
final class CorpseLoot {
    record Item(String name, long count) {}
    record Looted(CorpseType type, List<Item> items, long powder, long hotmXp, boolean keySaved) {}

    private final List<Item> items = new ArrayList<>();
    private CorpseType type;
    private Instant deadline;
    private Instant savedUntil = Instant.MIN;
    private boolean saved;
    private long powder;
    private long xp;

    Optional<Looted> accept(TextMatch line, Instant now) {
        if (line.pattern() == CorpsePatterns.HEADER) {
            var previous = finish();
            type = CorpseType.of(line.group("type")).orElse(CorpseType.UNKNOWN);
            deadline = now.plusSeconds(3);
            saved = !now.isAfter(savedUntil) && type.key().isPresent();
            savedUntil = Instant.MIN;
            return previous;
        }
        if (line.pattern() == CorpsePatterns.END) return finish();
        var expired = expire(now);
        if (line.pattern() == CorpsePatterns.SAVED) {
            savedUntil = now.plusSeconds(10);
        } else if (type != null) {
            reward(line.group("item"), line.group("count"));
        }
        return expired;
    }

    private void reward(String raw, String amount) {
        int start = 0;
        while (start < raw.length() && !Character.isLetterOrDigit(raw.charAt(start))) start++;
        String name = raw.substring(start).stripTrailing();
        long count = amount == null ? 1 : MiningTab.number(amount).orElse(0);
        if (name.isEmpty() || count <= 0) return;
        if (name.equalsIgnoreCase("Glacite Powder")) {
            powder += count;
        } else if (Character.isDigit(name.charAt(0)) && name.substring(name.indexOf(' ') + 1)
                .equalsIgnoreCase("HOTM Experience")) {
            xp += MiningTab.number(name).orElse(0);
        } else {
            items.add(new Item(name, count));
        }
    }

    Optional<Looted> expire(Instant now) {
        return type != null && !now.isBefore(deadline) ? finish() : Optional.empty();
    }

    private Optional<Looted> finish() {
        if (type == null) return Optional.empty();
        var result = new Looted(type, List.copyOf(items), powder, xp, saved);
        type = null;
        items.clear();
        powder = xp = 0;
        return Optional.of(result);
    }
}
