package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.garden.PlotPricing.Plan;
import io.github.maltenn.skyblockultimate.features.garden.PlotPricing.Quote;
import io.github.maltenn.skyblockultimate.features.garden.PlotSheet.Cost;
import io.github.maltenn.skyblockultimate.features.garden.PlotSheet.Entry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

record PlotCostCards(PlotSheet sheet, PlotPricing pricing, Settings settings) {
    private static final int LEVEL = 0x80FFAC42;
    private static final int SHORT = 0x805397FF;
    private static final int READY = 0x8056DF94;

    Element hover(Entry entry) {
        String title = "Plot " + entry.name();
        if (!entry.name().equals(entry.number())) title += " [" + entry.number() + "]";
        Element chip = switch (entry.status()) {
            case LOCKED_LEVEL -> Ui.chip("Garden level too low", Tone.WARNING);
            case LOCKED_COMPOST -> Ui.chip("Compost missing", Tone.ACCENT);
            case READY -> Ui.chip("Ready", Tone.SUCCESS);
            default -> Element.EMPTY;
        };
        List<Element> lines = new ArrayList<>();
        entry.cost().ifPresentOrElse(cost -> {
            lines.add(Ui.row("Cost", display(cost)));
            if (cost.compost().isPresent()) {
                if (cost.item().equals("Compost Bundle")) lines.add(Ui.row("That is", units(cost)));
                prices(lines, pricing.quote(cost));
            }
        }, () -> lines.add(Ui.hint("Cost unknown")));
        var group = entry.group();
        String level = "Garden Level " + entry.level().orElse(group.level);
        if (entry.level().isPresent()) {
            lines.add(Ui.header(level, entry.levelMet() ? Ui.chip("Met", Tone.SUCCESS)
                    : Ui.chip("Missing", Tone.WARNING)));
        } else lines.add(Ui.hint(level + " · from our own table"));
        lines.add(Ui.hint("+3 Farming Fortune, +5 SkyBlock XP"));
        int position = sheet.owned(group) + 1;
        String suffix = switch (position) {
            case 1 -> "st";
            case 2 -> "nd";
            case 3 -> "rd";
            default -> "th";
        };
        lines.add(Ui.hint(position + suffix + " of " + group.costs.size() + " in group " + group));
        int next = PlotCostTable.nextCost(group, position);
        lines.add(Ui.row("After this", next == 0 ? "Group complete" : display(Cost.table(next))));
        return Ui.card(Ui.header(title, chip), lines);
    }

    private static void prices(List<Element> lines, Quote quote) {
        double market = quote.coins().orElse(Double.NaN);
        double made = quote.made().orElse(Double.NaN);
        String label = quote.source().equals("BIN") ? "Auction" : "Bazaar";
        lines.add(Ui.header(label, Ui.chip(quote.source(), Tone.ACCENT)));
        lines.add(Ui.row("Buy", coins(quote.coins()),
                market < made ? Tone.SUCCESS : Tone.NEUTRAL));
        if (quote.fallback()) lines.add(Ui.hint("Bundle priced as 160 Compost"));
        if (quote.made().isPresent()) {
            lines.add(Ui.row("Composter", coins(quote.made()),
                    made < market ? Tone.SUCCESS : Tone.NEUTRAL));
        }
    }

    Element panel(Plan plan) {
        int left = sheet.locked().size();
        int owned = 24 - left;
        List<Element> lines = new ArrayList<>();
        lines.add(Ui.meter(owned / 24f));
        lines.add(Ui.row("Farming Fortune", "+" + owned * 3 + " of +" + 24 * 3));
        plan.next().ifPresent(next -> lines.add(Ui.row("Next plot",
                grouped(next.compost()) + " Compost · " + coins(next.coins()))));
        if (left > 0) {
            lines.add(Ui.row("All remaining", plan.remaining().isPresent()
                    ? grouped(plan.remaining().getAsLong()) + " Compost" : "Unknown"));
            if (plan.coins().isPresent()) lines.add(Ui.row(pricing.bundleSource().equals("BIN") ? "Buying it all" : "Bazaar", coins(plan.coins())));
            if (plan.made().isPresent()) lines.add(Ui.row("Composter", coins(plan.made())));
        }
        if (plan.estimated()) lines.add(Ui.hint("Prices changed, totals are estimates"));
        return Ui.card(Ui.header("Plots", Ui.value(owned + "/24 unlocked")), lines);
    }

    Optional<SlotDecoration> mark(Entry entry) {
        OptionalInt tint = !settings.get(PlotCosts.TINT) ? OptionalInt.empty() : switch (entry.status()) {
            case LOCKED_LEVEL -> color(settings.get(PlotCosts.COLOR_LEVEL), LEVEL);
            case LOCKED_COMPOST -> color(settings.get(PlotCosts.COLOR_COMPOST), SHORT);
            case READY -> color(settings.get(PlotCosts.COLOR_READY), READY);
            default -> OptionalInt.empty();
        };
        Optional<String> text = entry.cost().flatMap(cost -> switch (settings.get(PlotCosts.SLOT_TEXT)) {
            case "coins" -> pricing.quote(cost).coins().stream().mapToObj(v -> GardenHud.compact(Math.round(v))).findFirst();
            case "compost" -> cost.compost().stream().mapToObj(GardenHud::compact).findFirst();
            default -> Optional.empty();
        });
        return text.isEmpty() && tint.isEmpty() ? Optional.empty()
                : Optional.of(new SlotDecoration(text, 0xFFFFFF, tint));
    }

    private static OptionalInt color(String raw, int fallback) {
        String hex = raw.strip();
        if (hex.length() == 6) hex = "80" + hex;
        if (hex.length() != 8 || !hex.chars().allMatch(c -> Character.digit(c, 16) >= 0)) {
            return OptionalInt.of(fallback);
        }
        return OptionalInt.of(Integer.parseUnsignedInt(hex, 16));
    }

    record Tips(List<TooltipLine> normal, List<TooltipLine> shift) {}

    Tips tips(Cost cost) {
        var quote = pricing.quote(cost);
        String price = "Plot · " + coins(quote.coins());
        String extra = cost.compost().isPresent() ? units(cost) : display(cost);
        if (quote.made().isPresent()) extra += " · Composter " + coins(quote.made());
        return new Tips(List.of(new TooltipLine(price, TooltipLine.GOLD)),
                List.of(new TooltipLine(price + " · " + extra, TooltipLine.GOLD)));
    }

    private static String display(Cost cost) {
        return grouped(cost.amount()) + " " + cost.item() + (cost.amount() > 1 && cost.item().equals("Compost Bundle") ? "s" : "");
    }

    private static String units(Cost cost) { return grouped(cost.compost().getAsLong()) + " Compost"; }

    private static String grouped(long amount) { return String.format(java.util.Locale.ROOT, "%,d", amount); }

    private static String coins(OptionalDouble amount) {
        return amount.isPresent() ? GardenHud.compact(Math.round(amount.getAsDouble())) + " coins" : "No price";
    }
}
