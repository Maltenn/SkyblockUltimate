package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class FossilLoot {
    record Item(String name, long count) {}
    record Dig(List<Item> items, long dust, long powder, boolean empty) {}

    private final Map<String, Long> items = new LinkedHashMap<>();
    private Instant deadline;
    private long dust, powder;

    boolean open() { return deadline != null; }

    Optional<Dig> accept(TextMatch line, Instant now) {
        if (line.pattern() == FossilPatterns.EMPTY) {
            close();
            return Optional.of(new Dig(List.of(), 0, 0, true));
        }
        if (line.pattern() == FossilPatterns.DONE) {
            var previous = close();
            deadline = now.plusSeconds(3);
            return previous;
        }
        if (line.pattern() == ChestPatterns.END) return close();
        if (!open() || !now.isBefore(deadline)) return expire(now);
        if (line.pattern() == NucleusProfitPatterns.REWARD) {
            String raw = line.group("front") == null ? line.group("amount") : line.group("front");
            long count = raw == null ? 1 : MiningTab.number(raw).orElse(0);
            if (count > 0 && count <= Integer.MAX_VALUE) {
                String name = line.group("item").strip();
                // Fossil Dust became Fossil Essence in SkyBlock 0.24.4.
                if (name.equalsIgnoreCase("Fossil Essence") || name.equalsIgnoreCase("Fossil Dust")) dust += count;
                else if (name.equalsIgnoreCase("Glacite Powder")) powder += count;
                else items.merge(name, count, Long::sum);
            }
        }
        return Optional.empty();
    }

    Optional<Dig> expire(Instant now) {
        return open() && !now.isBefore(deadline) ? close() : Optional.empty();
    }

    private Optional<Dig> close() {
        if (!open()) return Optional.empty();
        var dig = new Dig(items.entrySet().stream().map(e -> new Item(e.getKey(), e.getValue())).toList(),
                dust, powder, false);
        deadline = null;
        items.clear();
        dust = powder = 0;
        return Optional.of(dig);
    }
}
