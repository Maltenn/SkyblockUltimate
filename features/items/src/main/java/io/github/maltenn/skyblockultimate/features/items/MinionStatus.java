package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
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
        return read(widget, new TextMemo<>(MinionStatus::entry));
    }

    static Optional<MinionStatus> read(TabWidget widget, TextMemo<Entry> memo) {
        memo.begin(MinionPatterns.ENTRY.compiled());
        var pair = ItemPatterns.MINION_SLOTS.compiled().matcher(widget.headerValue());
        if (!widget.name().equals("Minions") || !pair.matches()) return Optional.empty();
        long placed = MinionPatterns.number(pair.group(1));
        long slots = MinionPatterns.number(pair.group(2));
        if (placed < 0 || slots <= 0) return Optional.empty();
        List<Entry> entries = new ArrayList<>();
        for (String line : widget.lines()) {
            Entry entry = memo.get(line);
            if (entry != null) entries.add(entry);
        }
        return Optional.of(new MinionStatus(placed, slots, List.copyOf(entries)));
    }

    static Entry entry(String line) {
        var m = MinionPatterns.ENTRY.compiled().matcher(line);
        if (!m.matches()) return null;
        String amount = m.group("count");
        long count = amount == null ? 1 : MinionPatterns.number(amount);
        if (count <= 0) return null;
        String name = m.group("name").strip();
        if (!name.endsWith(" Minion")) name += " Minion";
        return new Entry(name, MinionPatterns.tier(m.group("tier")), count,
                Optional.ofNullable(m.group("status")).orElse("").strip());
    }

    List<Entry> attention(String okStatuses) {
        var ok = Arrays.stream(okStatuses.split(",")).map(String::strip).toList();
        return entries.stream().filter(e -> !e.status.isEmpty())
                .filter(e -> ok.stream().noneMatch(e.status::equalsIgnoreCase)).toList();
    }
}
