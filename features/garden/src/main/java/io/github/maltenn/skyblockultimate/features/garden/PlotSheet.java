package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.features.garden.PlotCostTable.Group;
import io.github.maltenn.skyblockultimate.features.garden.PlotGrid.Cell;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

record PlotSheet(Map<String, Entry> entries) {
    PlotSheet {
        entries = Map.copyOf(entries);
    }

    enum Status { OPEN, GREENHOUSE, LOCKED_LEVEL, LOCKED_COMPOST, READY, LOCKED }

    record Entry(Cell cell, String number, String name, Status status, Group group,
                 Optional<Cost> cost, OptionalInt level, boolean levelMet) {
        boolean locked() { return status != Status.OPEN && status != Status.GREENHOUSE; }
        int slot() { return cell.row() * 9 + cell.col() + 2; }
    }

    record Cost(String item, int amount, OptionalLong compost) {
        static Cost of(String item, int amount) {
            return new Cost(item, amount, switch (item) {
                case "Compost" -> OptionalLong.of(amount);
                case "Compost Bundle" -> OptionalLong.of((long) amount * PlotCostTable.BUNDLE);
                default -> OptionalLong.empty();
            });
        }

        static Cost table(int units) {
            return units >= PlotCostTable.BUNDLE ? of("Compost Bundle", units / PlotCostTable.BUNDLE)
                    : of("Compost", units);
        }

        static Optional<Cost> parse(String line) {
            var match = PlotCostPatterns.ITEM.compiled().matcher(line);
            if (!match.matches()) return Optional.empty();
            try {
                int amount = Integer.parseInt(match.group("amount").replace(",", ""));
                if (amount > 0) return Optional.of(of(match.group("item").strip(), amount));
            } catch (NumberFormatException overflow) {
                return Optional.empty();
            }
            return Optional.empty();
        }
    }

    static Optional<PlotSheet> read(Menu menu) {
        if (!PestFinder.CONFIGURE_MENU.test(menu.title())) return Optional.empty();
        var entries = new HashMap<String, Entry>();
        var plot = new LineMatcher(SprayPatterns.MENU_PLOT);
        var lines = new Lines();
        for (MenuItem item : menu.items()) {
            var cell = new Cell(item.slot() % 9 - 2, item.slot() / 9);
            var number = PlotGrid.number(cell);
            var match = number.isEmpty() ? null : plot.of(item.name());
            if (match == null) continue;
            String n = number.get();
            entries.put(n, parse(cell, n, match.group("plot").strip(), item.lore(), lines));
        }
        return Optional.of(new PlotSheet(entries));
    }

    /** The lore of one page. */
    private static final class Lines {
        final LineMatcher cost = new LineMatcher(PlotBook.COST);
        final LineMatcher greenhouse = new LineMatcher(PlotBook.GREENHOUSE);
        final LineMatcher shortage = new LineMatcher(PlotCostPatterns.SHORT);
        final LineMatcher ready = new LineMatcher(PlotCostPatterns.READY);
        final LineMatcher requirement = new LineMatcher(PlotCostPatterns.REQUIREMENT);
    }

    private static Entry parse(Cell cell, String n, String name, List<String> lore, Lines lines) {
        boolean locked = false, greenhouse = false, met = false, shortage = false, ready = false;
        Optional<Cost> cost = Optional.empty();
        OptionalInt level = OptionalInt.empty();
        for (int i = 0; i < lore.size(); i++) {
            String line = lore.get(i).strip();
            if (lines.cost.matches(line)) {
                locked = true;
                if (i + 1 < lore.size()) cost = Cost.parse(lore.get(i + 1).strip());
            }
            greenhouse |= lines.greenhouse.matches(line);
            shortage |= lines.shortage.matches(line);
            ready |= lines.ready.matches(line);
            var requirement = lines.requirement.of(line);
            if (requirement != null) {
                level = level(requirement.group("level"));
                met = level.isPresent() && requirement.group("met") != null;
            }
        }
        Status status;
        if (!locked) status = greenhouse ? Status.GREENHOUSE : Status.OPEN;
        else if (level.isPresent() && !met) status = Status.LOCKED_LEVEL;
        else if (shortage) status = Status.LOCKED_COMPOST;
        else if (cost.isPresent() && (met || ready)) status = Status.READY;
        else status = Status.LOCKED;
        return new Entry(cell, n, name, status, PlotCostTable.group(n), cost, level, met);
    }

    private static OptionalInt level(String text) {
        int roman = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X").indexOf(text);
        if (roman >= 0) return OptionalInt.of(roman + 1);
        try {
            int value = Integer.parseInt(text);
            return value > 0 ? OptionalInt.of(value) : OptionalInt.empty();
        } catch (NumberFormatException invalid) {
            return OptionalInt.empty();
        }
    }

    int owned(Group group) {
        int count = 0;
        for (Entry entry : entries.values()) if (entry.group == group && !entry.locked()) count++;
        return count;
    }

    List<Entry> locked() {
        return entries.values().stream().filter(Entry::locked).toList();
    }

    List<Entry> mismatches() {
        return locked().stream().filter(e -> e.cost.isEmpty() || e.cost.get().compost.orElse(-1)
                != PlotCostTable.nextCost(e.group, owned(e.group))).toList();
    }
}
