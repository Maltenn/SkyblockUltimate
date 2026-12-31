package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.MinionPlans.Plan;
import io.github.maltenn.skyblockultimate.features.items.MinionYield.Setup;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

/** Everything about one minion of the page, from what it brings down to every tier. */
final class MinionDetails {
    private static final int ITEMS = 6, MATERIALS = 10;
    private static final double HOPPER = 70;
    private static final double[] VISITS = {12, 24, 72, 168, 336};
    private final MinionPlans plans;
    private final Prices prices;
    private final long slots;

    /** @param slots minions a full set has */
    MinionDetails(MinionPlans plans, Prices prices, long slots) {
        this.plans = plans;
        this.prices = prices;
        this.slots = slots;
    }

    List<Element> of(Plan plan) {
        var body = new ArrayList<Element>();
        var minion = plan.minion();
        body.add(Ui.header(minion.key(plan.setup().tier()), MinionPage.name(plan), Element.EMPTY));
        body.add(Ui.keyRow("Coins a day", "+" + Format.shortNumber(plan.coins())));
        cost(body, plan);
        double full = plan.day().fullAfter();
        body.add(Ui.row("Storage full after", full > 90 * 24 ? "Months" : hours(full),
                full < plans.wish.hours() ? Tone.WARNING : Tone.NEUTRAL));
        need(body, plan);
        notes(body, plan);
        made(body, plan);
        fuel(body, plan);
        upgrades(body, plan);
        emptying(body, plan);
        set(body, plan);
        tiers(body, plan);
        materials(body, plan);
        return body;
    }

    /** Its fuel burns up and its rare drops are luck, which one number a day would hide. */
    List<Element> inferno(boolean shown) {
        var body = new ArrayList<Element>();
        body.add(Ui.header(MinionPlans.inferno().key(1), MinionPlans.inferno().name(), Element.EMPTY));
        body.add(Ui.row("Ranked", "No"));
        AccessoryDetails.note(body, "What it brings depends on its fuel and on luck. "
                + (shown ? "Open one on your island: its menu shows cost and profit a day."
                : "Turn on Inferno Minion in /sbu settings, then open one on your island."));
        return body;
    }

    /** A minion that is on no list, because a guess would rank it. */
    List<Element> unknown(MinionTable.Minion minion) {
        var body = new ArrayList<Element>();
        body.add(Ui.header(minion.key(1), minion.name(), Element.EMPTY));
        body.add(Ui.row("Makes", "Not known"));
        AccessoryDetails.note(body, "No source of ours says how much it makes, so it has no place in the lists.");
        return body;
    }

    private void cost(List<Element> body, Plan plan) {
        if (plan.price() == null) {
            body.add(Ui.row("Cost", "No price"));
            return;
        }
        body.add(Ui.row("Cost", Format.coins(plan.price().coins()) + (plan.price().found() ? " + Tier I" : "")));
        if (plan.extras() > 0) body.add(Ui.row(extras(plan), Format.coins(plan.extras())));
        owned(plan).ifPresent(chest -> body.add(Ui.row("Your " + chest, "counted")));
        if (plan.payback().isPresent()) body.add(Ui.row("Pays back in", days(plan.payback().getAsDouble())));
        if (plan.price().craft().isPresent() && plan.price().buy().isPresent()) {
            body.add(Ui.row(plan.price().bought() ? "Crafting it" : "Buying it", Format.coins(
                    (plan.price().bought() ? plan.price().craft() : plan.price().buy()).getAsDouble())));
        }
    }

    /** The chest that already stands beside the minions of this kind. */
    private Optional<String> owned(Plan plan) {
        int slots = plan.setup().chest();
        return slots == 0 || slots != plans.owned(plan.minion()) ? Optional.empty()
                : Optional.of(MinionPlans.chest(slots).map(MinionPlans.Chest::name).orElse("storage of " + slots + " slots"));
    }

    private void need(List<Element> body, Plan plan) {
        if (plan.need() == null) return;
        var need = plan.need();
        body.add(Ui.row(need.text(), switch (need.state()) {
            case MET -> "Done";
            case MISSING -> need.progress().isEmpty() ? "Not yet" : need.progress();
            case UNKNOWN -> need.progress().isEmpty() ? "Not seen" : need.progress();
        }, need.state() == AccessoryNeed.State.MET ? Tone.SUCCESS : need.state() == AccessoryNeed.State.MISSING ? Tone.WARNING : Tone.NEUTRAL));
        if (need.state() == AccessoryNeed.State.MISSING && need.share() >= 0) body.add(Ui.meter((float) need.share()));
    }

    private static boolean locked(Plan plan) {
        return plan.need() != null && plan.need().state() == AccessoryNeed.State.MISSING;
    }

    private void notes(List<Element> body, Plan plan) {
        if (plan.price() != null && plan.price().found()) {
            AccessoryDetails.note(body, "Tier I is no craft: you have to find or buy the first one.");
        }
        for (int tier = plan.setup().tier() + 1; plan.price() != null && tier <= plan.minion().tiers(); tier++) {
            if (plans.price(plan.minion(), tier, locked(plan)) != null) continue;
            AccessoryDetails.note(body, "No price is known for Tier " + Format.roman(tier) + ", so it may not be the best one.");
            break;
        }
        if (plan.price() != null && plan.price().bought()) {
            AccessoryDetails.note(body, "Bought in the Auction House. It does not count as a unique craft for minion slots.");
        }
        var marks = MinionFacts.drops(plan.minion().id()).stream().map(MinionFacts.Drop::mark).collect(Collectors.toSet());
        if (marks.contains(MinionFacts.Mark.LOW)) AccessoryDetails.note(body, "May bring more: how much is not certain.");
        else if (marks.contains(MinionFacts.Mark.DIFFER)) AccessoryDetails.note(body, "Sources differ on what it makes.");
        else if (marks.contains(MinionFacts.Mark.SINGLE)) AccessoryDetails.note(body, "What it makes comes from one source.");
    }

    private void made(List<Element> body, Plan plan) {
        AccessoryDetails.section(body, "Makes in a day");
        int shown = Ui.shown(plan.day().items().size(), ITEMS);
        plan.day().items().entrySet().stream()
                .sorted(Comparator.comparingDouble((Map.Entry<String, Double> item) -> -item.getValue() * plans.unit(item.getKey()))
                        .thenComparing(item -> -item.getValue())).limit(shown)
                .forEach(item -> body.add(Ui.itemRow(item.getKey(), count(item.getValue()) + "× " + name(item.getKey()),
                        plans.unit(item.getKey()) > 0 ? Format.coins(item.getValue() * plans.unit(item.getKey())) : "No price")));
        if (plan.day().items().size() > shown) body.add(Ui.hint("+" + (plan.day().items().size() - shown) + " more"));
        MinionPlans.xp(plan.day()).entrySet().stream().sorted(Map.Entry.comparingByKey()).filter(xp -> xp.getValue() >= 1)
                .forEach(xp -> body.add(Ui.row(xp.getKey() + " XP", "+" + Format.shortNumber(xp.getValue()))));
        double all = plan.day().unlimited(plan.setup().compacts(), plans::unit);
        long lost = all > 0 ? Math.round(100 * (1 - plan.coins() / all)) : 0;
        if (lost > 0) body.add(Ui.row("Lost to a full storage", lost + "%", Tone.WARNING));
    }

    private void fuel(List<Element> body, Plan plan) {
        AccessoryDetails.section(body, "Fuel");
        for (var fuel : MinionFacts.fuels()) {
            var price = plans.extra(fuel.item());
            if (price.isEmpty()) continue;
            double gain = plans.fuelGain(plan, fuel.item());
            body.add(Ui.itemRow(fuel.item(), name(fuel.item()), fuel.hours() == 0 ? (gain <= 0 ? "Nothing" : worth(gain, price.getAsDouble()))
                    : signed(gain - price.getAsDouble() * 24 / fuel.hours()) + "/day",
                    plan.setup().fuel().equals(fuel.item()) ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        AccessoryDetails.note(body, "What it adds and how long it takes to pay back. Fuel that burns up is counted after its price.");
    }

    private void upgrades(List<Element> body, Plan plan) {
        AccessoryDetails.section(body, "Upgrades, two fit");
        for (String upgrade : MinionPlans.upgrades(plan.minion())) {
            var price = plans.extra(upgrade);
            if (price.isEmpty()) continue;
            body.add(Ui.itemRow(upgrade, name(upgrade), worth(plans.gain(plan, upgrade), price.getAsDouble()),
                    plan.setup().upgrades().contains(upgrade) ? Tone.SUCCESS : Tone.NEUTRAL));
        }
    }

    private void emptying(List<Element> body, Plan plan) {
        AccessoryDetails.section(body, "By hand, a day");
        for (double hours : VISITS) {
            body.add(Ui.row("Every " + every(hours), Format.shortNumber(plans.coins(plan.minion(), plan.setup(), hours)),
                    hours == plans.wish.hours() ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        double hopper = plans.hopper(plan, HOPPER);
        if (hopper > 0) body.add(Ui.itemRow("ENCHANTED_HOPPER", "Never, with a hopper", Format.shortNumber(hopper)));
        if (plan.day().fullAfter() >= plans.wish.hours()) return;
        var bigger = MinionPlans.CHESTS.stream().filter(chest -> chest.slots() > plan.setup().chest()).toList();
        for (var chest : bigger) {
            var day = MinionYield.day(plan.minion(), plan.setup().withChest(chest.slots()), plans.wish.hours());
            if (day.fullAfter() < plans.wish.hours() && chest != bigger.getLast()) continue;
            double gain = day.coins(plans::unit) - plan.coins();
            var price = plans.extra(chest.item());
            body.add(Ui.row("With " + chest.name(), price.isPresent() ? worth(gain, price.getAsDouble()) : "+" + Format.shortNumber(gain) + "/day"));
            return;
        }
    }

    private void set(List<Element> body, Plan plan) {
        AccessoryDetails.section(body, "A full set of " + slots);
        body.add(Ui.row("Coins a day", "+" + Format.shortNumber(plan.coins() * slots)));
        plans.market(plan, slots).ifPresent(market -> {
            boolean slow = market.share() >= MinionPlans.SLOW;
            long percent = Math.round(100 * market.share());
            body.add(Ui.row("Of what the Bazaar takes", percent < 1 ? "Under 1%" : percent + "%", slow ? Tone.WARNING : Tone.NEUTRAL));
            if (slow) AccessoryDetails.note(body, "Sells slowly: mix it with others, or its price drops as you sell.");
        });
    }

    private void tiers(List<Element> body, Plan plan) {
        AccessoryDetails.section(body, "All tiers, same setup");
        var minion = plan.minion();
        for (int tier = 1; tier <= minion.tiers(); tier++) {
            var price = plans.price(minion, tier, locked(plan));
            double coins = plans.coins(minion, new Setup(tier, plan.setup().fuel(), plan.setup().upgrades(),
                    plan.setup().chest()), plans.wish.hours());
            body.add(Ui.row(Format.roman(tier), Format.shortNumber(coins) + (price == null ? " · No price" : " · costs "
                    + Format.shortNumber(price.coins()) + (price.found() || coins <= 0 ? "" : " · "
                    + days((price.coins() + plan.extras()) / coins))), tier == plan.setup().tier() ? Tone.SUCCESS : Tone.NEUTRAL));
        }
    }

    private void materials(List<Element> body, Plan plan) {
        if (plan.price() != null && plan.price().bought()) return;
        var parts = plans.materials(plan.minion(), plan.setup().tier());
        if (parts.isEmpty()) return;
        AccessoryDetails.section(body, "To craft up to here");
        for (var part : parts.subList(0, Math.min(MATERIALS, parts.size()))) material(body, part, plans.cost(part.getKey(), part.getValue()));
        if (parts.size() > MATERIALS) body.add(Ui.hint("+" + (parts.size() - MATERIALS) + " more"));
    }

    private void material(List<Element> body, Map.Entry<String, Long> part, OptionalDouble cost) {
        body.add(Ui.itemRow(part.getKey(), ShoppingListCard.count(part.getValue()) + "× " + name(part.getKey()), AccessoryDetails.price(cost)));
    }

    /** {@code 32× Enchanted Cobblestone}, or how many kinds. */
    String parts(MinionUpgrades.Upgrade step) {
        if (step.buy().size() != 1) return step.buy().size() + " materials";
        var part = step.buy().entrySet().iterator().next();
        return ShoppingListCard.count(part.getValue()) + "× " + name(part.getKey());
    }

    List<Element> craft(MinionUpgrades.Upgrade step) {
        var body = new ArrayList<Element>();
        var minion = MinionTable.find(step.minion()).orElseThrow();
        body.add(Ui.header(minion.key(step.tier()), step.minion() + " " + Format.roman(step.tier()), Element.EMPTY));
        body.add(Ui.keyRow("Cost", step.ready() ? "Nothing" : AccessoryDetails.price(step.coins())));
        AccessoryDetails.section(body, "Recipe");
        if (step.tier() > 1) body.add(Ui.itemRow(minion.key(step.tier() - 1), step.minion() + " " + Format.roman(step.tier() - 1), "Tier before"));
        for (var part : step.parts()) {
            body.add(Ui.itemRow(part.key(), ShoppingListCard.count(part.need()) + "× " + name(part.key()), part.have() >= part.need() ? "You have them"
                    : part.have() > 0 ? "have " + ShoppingListCard.count(part.have()) : "", part.have() >= part.need() ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        step.where().ifPresent(npc -> body.add(Ui.row("At", npc)));
        if (!step.buy().isEmpty()) {
            AccessoryDetails.section(body, "Cheapest to buy");
            step.buy().forEach((id, count) -> body.add(Ui.itemRow(id, ShoppingListCard.count(count) + "× " + name(id), "")));
        }
        return body;
    }

    List<Element> slot(CraftedMinions crafted, MinionUpgrades.Path path) {
        var body = new ArrayList<Element>();
        body.add(Ui.header("minecraft:chest", "Next minion slot", Element.EMPTY));
        body.add(Ui.row("Unique crafts", ShoppingListCard.count(crafted.uniqueCrafts())));
        crafted.nextSlot().ifPresent(next -> body.add(Ui.keyRow("Still to craft", Integer.toString(next.remaining()))));
        if (path != null) body.add(Ui.row(path.complete() ? "Cheapest way" : "The ones with a price", Format.coins(path.coins())));
        if (!crafted.complete()) AccessoryDetails.note(body, "Open every page of /craftedminions to find cheaper ones.");
        AccessoryDetails.note(body, "Every tier counts once. A minion you bought does not count.");
        return body;
    }

    private String name(String id) { return ShoppingListBook.name(prices, id); }

    private static String count(double amount) {
        return amount >= 1000 ? Format.shortNumber(amount) : Format.coins(amount >= 10 ? Math.floor(amount) : amount);
    }

    private static String signed(double coins) { return (coins >= 0 ? "+" : "") + Format.shortNumber(coins); }

    /** {@code +12k/day · 14 days}, or why not. */
    private String worth(double gain, double price) {
        if (gain <= 0) return "Others bring more";
        if (gain * 365 < price) return "Not worth its price";
        return "+" + Format.shortNumber(gain) + "/day · " + days(price / gain);
    }

    /** {@code Lava Bucket + Super Compactor 3000}, in short words. */
    static String extras(Setup setup) {
        var words = new ArrayList<String>();
        if (!setup.fuel().isEmpty()) words.add(word(setup.fuel()));
        words.addAll(names(setup.upgrades()));
        return String.join(" + ", words);
    }

    /** With the chest the player would buy, not with the one that is there. */
    String extras(Plan plan) {
        String words = extras(plan.setup());
        return plans.bought(plan.minion(), plan.setup()).map(chest -> words.isEmpty() ? chest.name() : words + " + " + chest.name()).orElse(words);
    }

    private static List<String> names(Collection<String> upgrades) {
        return upgrades.stream().map(MinionDetails::word).sorted().toList();
    }

    private static String word(String id) {
        return switch (id) {
            case "ENCHANTED_LAVA_BUCKET" -> "Lava";
            case "MAGMA_BUCKET" -> "Magma";
            case "PLASMA_BUCKET" -> "Plasma";
            case MinionYield.COMPACTOR -> "Compactor";
            case MinionYield.DWARVEN -> "Dwarven Compactor";
            case MinionYield.DIAMONDS -> "Diamonds";
            case MinionYield.SOIL -> "Corrupt Soil";
            case MinionYield.FLYCATCHER -> "Flycatcher";
            case MinionYield.EXPANDER -> "Expander";
            case MinionYield.SMELTER -> "Smelter";
            case "FLINT_SHOVEL" -> "Flint Shovel";
            case "ENCHANTED_EGG" -> "Enchanted Egg";
            default -> id;
        };
    }

    static String every(double hours) {
        return hours < 24 ? Math.round(hours) + "h" : hours == 24 ? "day" : Math.round(hours / 24) + " days";
    }

    static String hours(double hours) {
        if (hours < 1) return Math.max(1, Math.round(hours * 60)) + "m";
        return hours < 48 ? Math.round(hours) + "h" : days(hours / 24);
    }

    static String days(double days) {
        if (days < 1) return Math.max(1, Math.round(days * 24)) + "h";
        if (days >= 730) return Format.shortNumber(Math.floor(days / 365)) + " years";
        long whole = Math.round(days);
        return whole + (whole == 1 ? " day" : " days");
    }
}
