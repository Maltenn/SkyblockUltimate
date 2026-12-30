package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Session state belongs to one open training slot. Only offers seen there can be compared. */
final class FannPanel {
    private static final List<String> ORDER = List.of("Free", "Light", "Moderate", "Expert", "Ultra", "Turbo!");
    private record Rate(double cost, double daily) {}

    private final Map<String, Rate> rates = new HashMap<>();
    private final Set<FannOffer> seen = new HashSet<>();
    private final Settings settings;
    private final Prices prices;
    private final Values values;
    private final Triggers triggers;
    private final ValuePublisher<Long> xp;
    private final ValuePublisher<Long> level;
    private final ValuePublisher<Double> cost;
    private final ValuePublisher<Double> perBit;
    private final ValuePublisher<Long> net;
    private MenuContents snapshot;
    private FannOffer.Pet comparedPet;
    private FannOffer current;
    private Element card = Element.EMPTY;

    FannPanel(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        xp = context.own(values.publish(PetLevelProfit.FANN_XP));
        level = context.own(values.publish(PetLevelProfit.FANN_LEVEL));
        cost = context.own(values.publish(PetLevelProfit.FANN_COINS_PER_XP));
        perBit = context.own(values.publish(PetLevelProfit.FANN_XP_PER_BIT));
        net = context.own(values.publish(PetLevelProfit.FANN_NET));
        context.on(MenuChanged.class, change -> {
            if (snapshot != null && (change.menu().isEmpty()
                    || !change.menu().get().title().equals(snapshot.menu().orElseThrow().title()))) close();
        });
        context.on(PricesUpdated.class, ignored -> refresh());
        context.own(settings.onChange(PetLevelProfit.FANN, ignored -> close()));
        context.own(settings.onChange(PetLevelProfit.FANN_COMPARE, ignored -> {
            rates.clear();
            refresh();
        }));
    }

    Element panel(MenuContents contents) {
        if (contents.equals(snapshot)) return card;
        var menu = contents.menu().orElse(null);
        if (snapshot != null && (menu == null || !menu.title().equals(snapshot.menu().orElseThrow().title()))) close();
        if (menu == null || !settings.get(PetLevelProfit.FANN)) return Element.EMPTY;
        var offer = FannOffer.read(contents).orElse(null);
        if (offer == null && snapshot == null) return Element.EMPTY;
        snapshot = contents;
        var pet = (offer == null ? FannOffer.singlePet(contents) : offer.pet()).orElse(null);
        if (comparedPet != null && !comparedPet.equals(pet)) rates.clear();
        comparedPet = pet;
        current = offer;
        if (offer == null) clear();
        else refresh();
        return card;
    }

    private void close() {
        snapshot = null;
        comparedPet = null;
        current = null;
        seen.clear();
        rates.clear();
        clear();
    }

    private void clear() {
        card = Element.EMPTY;
        xp.clear();
        level.clear();
        cost.clear();
        perBit.clear();
        net.clear();
    }

    private void refresh() {
        if (current == null) return;
        var plan = FannPlan.calculate(current, prices, AuctionFees.claimRate(values));
        xp.set(Math.round(plan.useful()));
        if (plan.level() > 0) level.set((long) plan.level());
        else level.clear();
        if (plan.coinsPerXp() > 0) cost.set(plan.coinsPerXp());
        else cost.clear();
        if (plan.xpPerBit() > 0) perBit.set(plan.xpPerBit());
        else perBit.clear();
        plan.net().ifPresentOrElse(value -> net.set(Math.round(value)), net::clear);
        card = render(plan);
        if (seen.add(current)) {
            triggers.fire(Id.of("items.fann_offer"), Map.of("type", current.type(),
                    "pet", current.pet().map(p -> p.info().type()).orElse(""), "xp", Math.round(plan.useful()),
                    "coins", current.coins(), "bits", current.bits(), "level", plan.level()));
        }
    }

    private Element render(FannPlan plan) {
        if (plan.useful() == 0) return Ui.card("Fann", Ui.hint("Already max level"));
        var rows = new ArrayList<Element>();
        if (plan.level() > 0) rows.add(Ui.row("Level", plan.before() + " → " + plan.level()));
        rows.add(Ui.row("XP", Format.shortNumber(plan.useful())
                + (plan.wasted() > 0 ? " · " + Format.shortNumber(plan.wasted()) + " wasted" : "")));
        if (plan.coinsPerXp() > 0) rows.add(Ui.row("Cost", costText(plan.coinsPerXp())));
        if (plan.xpPerBit() > 0) rows.add(Ui.row("Bits", grouped(plan.xpPerBit()) + " XP per Bit"));
        plan.net().ifPresent(value -> {
            String prefix = (plan.rough() ? "~" : "") + (value > 0 ? "+" : "");
            Tone tone = value > 0 ? Tone.SUCCESS : Tone.DANGER;
            if (value != 0) rows.add(Ui.row("Resale", prefix + Format.coins(value), tone));
            if (current.bits() > 0 && value != 0) {
                rows.add(Ui.row("Coins per Bit", prefix + grouped(value / current.bits()), tone));
            }
        });
        if (settings.get(PetLevelProfit.FANN_COMPARE) && current.pet().isPresent()) compare(rows, plan);
        return Ui.card(Ui.header("Fann"), rows);
    }

    private void compare(List<Element> rows, FannPlan plan) {
        var pet = current.pet().orElseThrow().info();
        PetLevelQuote.offerRate(pet.type(), pet.tier(), prices).ifPresent(rate ->
                rows.add(Ui.row("Level 100 offer", costText(rate),
                        rate < plan.coinsPerXp() ? Tone.ACCENT : Tone.NEUTRAL)));
        if (!current.type().isEmpty() && (plan.coinsPerXp() > 0 || current.type().equals("Free"))) {
            rates.put(current.type(), new Rate(plan.coinsPerXp(), current.daily()));
        }
        if (rates.size() < 2) return;
        double cheapest = rates.values().stream().mapToDouble(Rate::cost).min().orElseThrow();
        rows.add(Ui.header("Compared"));
        for (String type : ORDER) {
            Rate rate = rates.get(type);
            if (rate == null) continue;
            String detail = rate.cost() == 0 ? "" : costText(rate.cost());
            if (rate.daily() > 0) detail += (detail.isEmpty() ? "" : " · ") + Format.shortNumber(rate.daily()) + "/day";
            rows.add(Ui.row(type, detail + (rate.cost() == cheapest ? " · cheapest" : ""), rate.cost() == cheapest ? Tone.SUCCESS : Tone.NEUTRAL));
        }
    }

    private static String costText(double value) {
        return PetLevelQuote.perXp(value) + " coins/XP";
    }

    private static String grouped(double value) {
        if (Math.abs(value) < 1) return PetLevelQuote.perXp(value);
        return String.format(Locale.ROOT, "%,d", Math.round(value));
    }
}
