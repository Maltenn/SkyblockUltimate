package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.Duration;
import java.util.*;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

import static io.github.maltenn.skyblockultimate.features.garden.ComposterPayback.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgrade.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradeSheet.Upgrade;

/**
 * @param have how many of an ingredient the player has, by the name the menu gives it
 * @param price coins for one of an item by id, not finite when unknown
 */
record ComposterUpgradeCards(ComposterPayback plan, Optional<Long> balance, Function<String, OptionalLong> have,
                             ToDoubleFunction<String> price) {
    record Tips(List<TooltipLine> normal, List<TooltipLine> shift) {}

    private static String time(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    private static String coins(double amount) {
        return (amount < 0 ? "−" : "") + GardenHud.compact(Math.round(Math.abs(amount)));
    }

    private static String step(Result r) {
        int level = r.entry().level();
        return r.upgrade().title + " " + level + (r.entry().maxed() ? "" : "→" + (level + 1));
    }

    private static String cost(Result r) {
        return coins(r.total().orElseThrow()) + (r.withoutBrass() ? " without Brass" : "");
    }

    private String status(Result r) {
        return switch (r.verdict()) {
            case PAYS -> time(r.seconds());
            case MAXED -> "Max";
            case NO_COST -> "Cost not shown";
            case UNPRICED -> "No price";
            case LOSS -> "At a loss";
            case NO_QUOTE -> plan.complete() ? "No price" : "Some tiers not read";
            case NO_GAIN -> r.tankAfter() > r.tankBefore()
                    ? "+" + time(r.tankAfter() - r.tankBefore()) + " tank" : "No gain";
        };
    }

    private Tone tone(Result r) {
        return switch (r.verdict()) {
            case LOSS -> Tone.DANGER;
            default -> best(r) ? Tone.SUCCESS : Tone.NEUTRAL;
        };
    }

    private boolean best(Result r) { return r.pays() && plan.ranked().getFirst() == r; }

    /** The way to the last tier of these upgrades, empty when done or when the menu's own costs disagree with our table. */
    private Optional<Element> rest(String label, List<Result> results) {
        var levels = new EnumMap<Upgrade, Integer>(Upgrade.class);
        for (var r : results) {
            if (!ComposterCosts.DEFAULT.agrees(r.upgrade(), r.entry())) return Optional.empty();
            levels.put(r.upgrade(), r.entry().level());
        }
        var rest = ComposterCosts.DEFAULT.rest(levels, price);
        if (rest.tiers() < 2) return Optional.empty();
        return Optional.of(Ui.row(label, (rest.coins().isPresent() ? coins(rest.coins().getAsDouble()) + " · " : "")
                + GardenHud.compact(rest.brass()) + " Brass"));
    }

    /** Whether everything the tier takes is in the inventory and the sacks. */
    private boolean covered(Result r) {
        return !r.entry().maxed() && !r.ingredients().isEmpty() && balance.orElse(0L) >= r.brass()
                && r.ingredients().stream().allMatch(i -> have.apply(i.part().name()).orElse(0) >= i.part().amount());
    }

    Element panel() {
        var rows = new ArrayList<Element>();
        for (var r : plan.ranked()) {
            String value = status(r);
            if (r.total().isPresent() && r.verdict() != Verdict.LOSS) {
                value = cost(r) + (plan.complete() && r.verdict() != Verdict.NO_QUOTE ? " · " + value : "");
            }
            rows.add(Ui.row(step(r), value, covered(r) ? Tone.SUCCESS : tone(r)));
        }
        if (plan.complete()) rest("All to 25", plan.ranked()).ifPresent(rows::add);
        if (!plan.complete()) rows.add(Ui.hint("Some tiers not read"));
        else if (plan.ranked().stream().anyMatch(r -> r.verdict() == Verdict.NO_QUOTE)) {
            rows.add(Ui.hint("Payback needs Compost and fuel prices"));
        } else if (plan.hours() > 0) rows.add(Ui.hint("Refilled every " + plan.hours() + "h"));
        var header = plan.best().map(r -> Ui.header("Upgrades", Ui.chip(time(r.seconds()), Tone.SUCCESS)))
                .orElseGet(() -> Ui.header("Upgrades"));
        return Ui.card(header, rows);
    }

    private static String brass(Optional<Long> balance, long needed) {
        return balance.map(n -> String.format(Locale.US, "%,d/", n)).orElse("")
                + String.format(Locale.US, "%,d", needed);
    }

    Element hover(Result r) {
        var rows = new ArrayList<Element>();
        double missing = 0;
        boolean owned = false;
        for (var ingredient : r.ingredients()) {
            var p = ingredient.part();
            var price = ingredient.price();
            var has = have.apply(p.name());
            boolean enough = has.orElse(0) >= p.amount();
            String count = has.isPresent() ? " " + GardenHud.compact(Math.min(has.getAsLong(), p.amount())) + "/"
                    + GardenHud.compact(p.amount()) : " ×" + p.amount();
            rows.add(Ui.row(p.name() + count, price.isPresent()
                    ? coins(price.getAsDouble()) : "No price", enough ? Tone.SUCCESS : Tone.NEUTRAL));
            owned |= has.orElse(0) > 0;
            if (!enough) missing += price.orElse(Double.NaN) * (p.amount() - has.orElse(0)) / p.amount();
        }
        if (r.brass() > 0) {
            String extra = r.brassCoins().isPresent() ? " · " + coins(r.brassCoins().getAsDouble()) : "";
            rows.add(Ui.symbolRow("Brass", brass(balance, r.brass()) + extra,
                    balance.orElse(r.brass()) < r.brass() ? Tone.WARNING : Tone.NEUTRAL));
        }
        rows.add(Ui.row("Total", r.total().isPresent() ? cost(r) : status(r), tone(r)));
        if (covered(r)) rows.add(Ui.chip("You have it all", Tone.SUCCESS));
        else if (owned && missing > 0) rows.add(Ui.keyRow("Still to buy", coins(missing)));
        if (!r.entry().maxed()) {
            if (Double.isFinite(r.gain())) {
                rows.add(Ui.row("Profit/h", coins(r.before()) + " → " + coins(r.after())));
            }
            if (r.total().isPresent() && r.verdict() != Verdict.NO_QUOTE) rows.add(Ui.row("Payback", status(r), tone(r)));
            if (plan.complete() && r.tankBefore() != r.tankAfter()) {
                rows.add(Ui.row("Full tank", time(r.tankBefore()) + " → " + time(r.tankAfter())));
            }
            rest("To level 25", List.of(r)).ifPresent(rows::add);
            var quote = plan.quote();
            if (plan.complete() && !quote.matter().isEmpty() && !quote.fuel().isEmpty()) {
                rows.add(Ui.hint("With " + quote.matter().getFirst().name() + " and " + quote.fuel().getFirst().name()));
            }
        }
        return Ui.card(Ui.header(step(r)), rows);
    }

    Tips tips(Result r) {
        String line = switch (r.verdict()) {
            case PAYS -> "Payback " + status(r);
            case LOSS, NO_GAIN -> status(r);
            default -> "";
        };
        if (r.total().isPresent()) line += (line.isEmpty() ? "" : " · ") + coins(r.total().getAsDouble()) + " coins"
                + (r.withoutBrass() ? " without Brass" : "");
        if (line.isEmpty()) return new Tips(List.of(), List.of());
        String extra = Double.isFinite(r.gain()) ? " · " + ComposterQuote.signed(r.gain()) + "/h" : "";
        return new Tips(List.of(new TooltipLine(line, TooltipLine.GOLD)),
                List.of(new TooltipLine(line + extra, TooltipLine.GOLD)));
    }

    static String shortTime(long seconds) {
        if (seconds < 3600) return "<1h";
        if (seconds < 48 * 3600) return seconds / 3600 + "h";
        return seconds > 99 * 86400 ? "99d+" : seconds / 86400 + "d";
    }

    Optional<SlotDecoration> mark(Result r, boolean text, boolean tint) {
        var label = text && r.pays() ? Optional.of(shortTime(r.seconds())) : Optional.<String>empty();
        var color = !tint ? OptionalInt.empty() : best(r) ? OptionalInt.of(0x8056DF94)
                : r.entry().ready() ? OptionalInt.of(0x80FFAC42) : OptionalInt.empty();
        return label.isEmpty() && color.isEmpty() ? Optional.empty()
                : Optional.of(new SlotDecoration(label, 0xFFFFFF, color));
    }

    static Element hud(ValueReader values) {
        var name = values.get(NEXT);
        if (name.isEmpty()) return Element.EMPTY;
        return Ui.card(Ui.row("Next upgrade", name.get() + " " + values.get(LEVEL).orElse(0L)),
                Ui.row("Pays back in", time(values.get(PAYBACK).orElse(0L))),
                Ui.row("Cost", coins(values.get(COST).orElse(0d))),
                Ui.symbolRow("Brass", brass(values.get(SkyblockValues.BRASS), values.get(BRASS).orElse(0L))));
    }
}
