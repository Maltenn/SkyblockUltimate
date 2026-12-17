package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

record MinionStatus(long placed, long slots, List<Entry> entries) {
    record Entry(String name, int tier, long count, String status) {
        String label() {
            return name + " " + Format.roman(tier);
        }
    }

    static Optional<MinionStatus> read(TabWidget widget) {
        String[] pair = widget.headerValue().split("/", -1);
        if (!widget.name().equals("Minions") || pair.length != 2) return Optional.empty();
        long placed = MinionPatterns.number(pair[0]);
        long slots = MinionPatterns.number(pair[1]);
        if (placed < 0 || slots <= 0) return Optional.empty();
        List<Entry> entries = new ArrayList<>();
        for (String line : widget.lines()) {
            var m = MinionPatterns.ENTRY.compiled().matcher(line);
            if (!m.matches()) continue;
            long count = m.group("count") == null ? 1 : MinionPatterns.number(m.group("count"));
            if (count > 0) entries.add(new Entry(m.group("name"), MinionPatterns.tier(m.group("tier")),
                    count, Optional.ofNullable(m.group("status")).orElse("").strip()));
        }
        return Optional.of(new MinionStatus(placed, slots, List.copyOf(entries)));
    }

    List<Entry> attention(String okStatuses) {
        var ok = Arrays.stream(okStatuses.split(",")).map(String::strip).toList();
        return entries.stream().filter(e -> !e.status.isEmpty())
                .filter(e -> ok.stream().noneMatch(e.status::equalsIgnoreCase)).toList();
    }
}
