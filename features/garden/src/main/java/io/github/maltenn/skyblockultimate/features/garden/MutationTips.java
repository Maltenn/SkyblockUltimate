package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.features.garden.MutationTable.Mutation;
import io.github.maltenn.skyblockultimate.features.garden.MutationTable.Need;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.stream.Collectors;

/** What the mod says about a mutation. Stock is what lies in sacks and inventory, empty when unknown. */
final class MutationTips {
    private static final int PER_LINE = 3;

    private MutationTips() {}

    /** Only mutations are counted: base crops grow from seeds, and nobody runs out of those. */
    private static boolean counted(Need need) {
        return MutationTable.BUNDLED.byId().containsKey(need.id());
    }

    /** Whether the player owns enough of every mutation it needs. False when it needs none. */
    static boolean inStock(Mutation mutation, Function<String, OptionalLong> stock) {
        var needs = mutation.needs().stream().filter(MutationTips::counted).toList();
        return !needs.isEmpty() && needs.stream().allMatch(n -> stock.apply(n.id()).orElse(0) >= n.plants());
    }

    static List<TooltipLine> lines(Mutation mutation, Function<String, OptionalLong> stock) {
        var lines = new ArrayList<TooltipLine>();
        int color = inStock(mutation, stock) ? TooltipLine.GREEN : TooltipLine.GRAY;
        if (mutation.needs().isEmpty()) lines.add(new TooltipLine(mutation.way(), color));
        for (int from = 0; from < mutation.needs().size(); from += PER_LINE) {
            var part = mutation.needs().subList(from, Math.min(mutation.needs().size(), from + PER_LINE));
            lines.add(new TooltipLine((from == 0 ? "Grows next to " : "and ") + list(part), color));
        }
        for (var need : mutation.needs()) {
            var have = counted(need) ? stock.apply(need.id()) : OptionalLong.empty();
            if (have.isEmpty()) continue;
            lines.add(new TooltipLine("You have " + have.getAsLong() + "/" + need.plants() + " " + need.name(),
                    have.getAsLong() >= need.plants() ? TooltipLine.GREEN : TooltipLine.RED).asDetail());
        }
        lines.add(new TooltipLine(facts(mutation), TooltipLine.GRAY).asDetail());
        var used = MutationTable.BUNDLED.usedFor(mutation.id());
        for (int from = 0; from < used.size(); from += PER_LINE) {
            lines.add(new TooltipLine((from == 0 ? "Used for " : "and ") + used.subList(from, Math.min(used.size(), from + PER_LINE))
                    .stream().map(Mutation::name).collect(Collectors.joining(", ")), TooltipLine.GRAY).asDetail());
        }
        return List.copyOf(lines);
    }

    private static String list(List<Need> needs) {
        return needs.stream().map(Need::toString).collect(Collectors.joining(", "));
    }

    private static String facts(Mutation m) {
        var parts = new ArrayList<String>();
        parts.add("On " + m.ground());
        if (m.size() > 1) parts.add(m.size() + "x" + m.size());
        if (m.chance() > 0) parts.add(m.chanceText() + " a cycle");
        parts.add(m.stages() == 0 ? "ready at once" : m.stages() + " stages");
        return String.join(" · ", parts);
    }

    /** One line for chat. */
    static String line(Mutation m) {
        return m.name() + ": " + (m.needs().isEmpty() ? m.way() : list(m.needs())) + " · " + facts(m);
    }
}
