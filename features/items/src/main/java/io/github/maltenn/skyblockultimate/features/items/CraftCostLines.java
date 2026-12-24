package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.price.CraftQuote;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class CraftCostLines {
    private CraftCostLines() {}

    record View(double cost, double saving, double profit, List<TooltipLine> normal, List<TooltipLine> shift) {
        static final View EMPTY = new View(0, 0, 0, List.of(), List.of());
    }

    static View build(CraftQuote quote, int count, double buy, double proceeds, long threshold) {
        double cost = quote.unitCost() * count;
        double saving = buy * count - cost;
        double profit = proceeds - cost;
        var lines = new ArrayList<TooltipLine>();
        String text = "Craft cost " + Format.coins(cost);
        if (saving > 0 && cost * 100 <= buy * count * (100 - threshold))
            text += " · saves " + Format.coins(saving);
        lines.add(new TooltipLine(text, TooltipLine.AQUA, true));
        if (profit > 0) lines.add(new TooltipLine("Craft and sell: +" + Format.coins(profit), TooltipLine.GREEN, true));
        var normal = List.copyOf(lines);
        if (quote.rough()) detail(lines, "Rough: some prices are missing");
        if (quote.route() == CraftQuote.Route.NPC_SHOP) detail(lines, "NPC shop");
        for (var part : quote.parts()) {
            String route = switch (part.route()) {
                case AUCTION -> "AH";
                case BUY_ORDER -> "buy order";
                case INSTANT_BUY -> "instant buy";
                case NPC_SHOP -> "NPC shop";
                case CRAFT -> "craft";
            };
            double quantity = part.count() * count;
            detail(lines, (quantity == 1 ? "" : Format.shortNumber(quantity) + "× ")
                    + name(part.key()) + " · " + route);
        }
        quote.time().ifPresent(t -> detail(lines, "Forge time " + t.toString().substring(2).toLowerCase(Locale.ROOT)));
        quote.requirement().ifPresent(r -> detail(lines, r));
        return new View(cost, saving, profit, normal, List.copyOf(lines));
    }

    private static void detail(List<TooltipLine> lines, String text) {
        lines.add(new TooltipLine(text, TooltipLine.GRAY, true));
    }

    private static String name(String key) {
        var text = new StringBuilder();
        boolean first = true;
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            text.append(c == '_' ? ' ' : first ? c : Character.toLowerCase(c));
            first = c == '_';
        }
        return text.toString();
    }
}
