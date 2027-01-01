package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.items.MuseumRanking.Way;
import java.util.*;

final class MuseumPanel {
    /** Sellers that /sbu area does not know: no button for a way that would lead nowhere. */
    private static final Set<String> NO_WAY = Set.of("NPC shop", "Argofay Threebrother 1", "Argofay Threebrother 2",
            "Argofay Threebrother 3", "Argofay Trafficker 1", "Argofay Trafficker 2", "Argofay Trafficker 3",
            "Argofay Trafficker 4", "Chipper McPickaxe", "Duncan", "Golden Dragon Egg", "Jade Dragon",
            "Joyful Viking", "Master Librarian", "Odawa", "Old Election Box", "Pesthunter Phillip", "Pig Shop", "SkyMart",
            "Sun Gecko Essence Shop", "Tomioka", "Trinity", "Tyashoi Alchemist", "Vargul", "Winona", "Zodd", "ttemme .rD");

    static boolean leads(String seller) {
        return !NO_WAY.contains(seller);
    }

    private static String label(String piece, Prices prices) {
        return prices.nameForId(piece).orElse(piece.replace('_', ' '));
    }

    private static String from(Way way) {
        return way.craft() ? "craft" : way.seller();
    }

    /** What is still to get, where and at what price; a click leads to the seller or searches the first missing piece. */
    private static PanelPart part(MuseumRanking.Row row, Prices prices) {
        var lore = new ArrayList<String>();
        for (String piece : row.entry().pieces()) {
            if (row.entry().pieces().size() == 1 && !row.owned()) break;
            Way way = row.lacking().get(piece);
            String state = way == null ? "§aowned" : Double.isFinite(way.coins()) ? "§f" + Format.coins(way.coins())
                    + (way.market() ? "" : " §7· " + from(way)) : "§fmissing";
            lore.add("§7" + label(piece, prices) + ": " + state);
        }
        row.lacking().values().stream().map(Way::check).filter(s -> !s.isEmpty()).distinct()
                .forEach(need -> lore.add("§7Check " + need));
        row.lacking().values().stream().filter(way -> !way.blocked().isEmpty()).findFirst()
                .ifPresent(way -> lore.add("§7" + way.hint()));
        if (!row.owned() && Double.isFinite(row.rate())) lore.add("§7Coins per XP: §f" + Format.coins(row.rate()));
        return new PanelPart(Optional.of(new ItemTip(row.entry().pieces().getFirst(), "§f" + row.name(), lore)),
                click(row, prices));
    }

    private static Optional<MenuButton> click(MuseumRanking.Row row, Prices prices) {
        if (row.owned() || row.entry().bound()) return Optional.empty();
        var first = row.lacking().entrySet().stream().filter(e -> e.getValue().needsRecipe()).findFirst()
                .orElseGet(() -> row.lacking().entrySet().iterator().next());
        Way way = first.getValue();
        if (!way.seller().isEmpty()) return !leads(way.seller()) ? Optional.empty()
                : Optional.of(new MenuButton("museum_seller", "Show the way", "minecraft:compass",
                        "sbu area " + way.seller(), MenuButtons.State.NORMAL, false));
        if (way.craft() || way.needsRecipe()) return Optional.of(new MenuButton("museum_recipe", "Show the recipe", "minecraft:crafting_table",
                "sbu recipe " + label(first.getKey(), prices), MenuButtons.State.NORMAL, false));
        if (prices.valuation() == Valuation.NPC) return Optional.empty();
        return Optional.of(new MenuButton("museum_search", "Search auctions", "minecraft:paper",
                "ahs " + label(first.getKey(), prices), MenuButtons.State.NORMAL, false));
    }

    static Element build(List<MuseumRanking.Row> rows, MuseumBook book, MuseumGoal goal, Prices prices, long resale,
                         Map<Element, PanelPart> parts) {
        if (rows.isEmpty() && goal == null) return Element.EMPTY;
        var body = new ArrayList<Element>();
        boolean dear = false;
        for (var row : rows) {
            Element line = Ui.itemRow(row.entry().pieces().getFirst(), row.name() + (row.owned() ? " · owned" : ""),
                    row.xp() + (row.cost().isEmpty() ? "" : " · " + row.cost()));
            body.add(line);
            parts.put(line, part(row, prices));
            row.lacking().values().stream().filter(Way::needsRecipe).findFirst().ifPresent(way ->
                    body.add(Ui.hint(way.hint())));
            dear |= row.dear(resale);
            if (row.entry().pieces().size() == 1) {
                for (Way way : row.lacking().values()) {
                    if (!way.market()) body.add(Ui.hint(way.craft() ? "Cheapest to craft" : "Sold by " + way.seller()));
                }
            } else {
                var pieces = new StringJoiner(", ");
                for (String piece : row.entry().pieces()) {
                    String label = label(piece, prices);
                    if (label.regionMatches(true, 0, row.name() + " ", 0, row.name().length() + 1)) {
                        label = label.substring(row.name().length() + 1);
                    }
                    if (pieces.length() > 0 && pieces.length() + label.length() > 36) {
                        body.add(Ui.hint(pieces.toString()));
                        pieces = new StringJoiner(", ");
                    }
                    pieces.add(label);
                }
                body.add(Ui.hint(pieces.toString()));
            }
        }
        if (dear) body.add(Ui.hint("Donated items can't be sold again"));
        var footer = new StringJoiner(" · ");
        if (book.done != null) footer.add(String.format(Locale.US, "%,d/%,d donated", book.done, book.total));
        if (book.xp != null) footer.add(String.format(Locale.US, "%,d/%,d XP", book.xp, book.xpTotal));
        if (footer.length() > 0) body.add(Ui.hint(footer.toString()));
        if (goal != null) body.add(Ui.hint(goal.line(rows)));
        return Ui.card(Ui.header(rows.isEmpty() ? "Museum" : "Missing"), body);
    }
}
