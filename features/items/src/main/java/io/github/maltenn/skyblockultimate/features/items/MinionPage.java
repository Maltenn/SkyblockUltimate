package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.MinionPlans.Plan;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

/** The page behind {@code /sbu minions}. It shows and never crafts, buys or places anything. */
final class MinionPage implements RankedPage {
    static final int COINS = 0, PAYBACK = 1, XP = 2, SLOT = 3;
    static final String SETUP = "setup", NEXT = "slot", UNKNOWN = "unknown:";
    private static final Setting<Boolean> LIST = Setting.toggle("items.shopping_list.enabled", true);
    private static final Setting<Boolean> INFERNO_CARD = Setting.toggle("items.inferno_minion.enabled", true);
    private static final List<String> SKILLS = List.of("Mining", "Farming", "Combat", "Foraging", "Fishing");

    /** A minion under this share of the best one's coins is not worth its slot. */
    private static final double LITTLE = 0.05;

    /** Where the page looks: {@link MinionPlanner}. */
    interface Source {
        /** Equal while nothing the page shows has changed. */
        Object state();
        MinionPlans plans();
        /** With what the player holds counted as free. */
        MinionUpgrades crafts();
        CraftedMinions crafted();
        double budget();
        long slots();
        Prices prices();
        Settings settings();
        Instant now();
        void wiki(String name);
    }

    private final Source source;
    private Object seen;
    private Object listed;
    private long version;
    private boolean fresh;
    private MinionPlans plans;
    private MinionDetails details;
    private CraftedMinions crafted;
    private Optional<MinionUpgrades.Path> path = Optional.empty();
    private final Map<String, Plan> shown = new HashMap<>();
    private final Map<String, MinionUpgrades.Upgrade> crafts = new HashMap<>();
    private final List<List<Row>> tabs = new ArrayList<>();

    MinionPage(Source source) { this.source = source; }

    @Override public String title() { return "Minions"; }

    @Override
    public long version() {
        var now = source.state();
        if (!now.equals(seen)) {
            seen = now;
            version++;
            fresh = false;
        }
        // Only the button changes with it, so nothing is worked out again.
        var list = List.of(source.settings().get(ShoppingList.ITEMS), source.settings().get(LIST));
        if (!list.equals(listed)) {
            listed = list;
            version++;
        }
        return version;
    }

    private void read() {
        version();
        if (fresh) return;
        fresh = true;
        shown.clear();
        crafts.clear();
        tabs.clear();
        plans = source.plans();
        crafted = source.crafted();
        details = new MinionDetails(plans, source.prices(), source.slots());
        var next = MinionCards.open(crafted);
        path = next.isEmpty() ? Optional.empty() : crafted.nextSlot().map(slot -> source.crafts().path(next, slot.remaining()));
        var best = new ArrayList<Plan>();
        var quick = new ArrayList<Plan>();
        for (var minion : MinionPlans.minions()) {
            var pair = plans.best(minion);
            if (pair.coins() == null) continue;
            best.add(pair.coins());
            quick.add(pair.quick());
        }
        var coins = ranked("coins:", best, Comparator.comparingDouble((Plan plan) -> -plan.coins()), 0);
        if (plans.infernoOpen()) {
            coins.add(new Row(UNKNOWN + MinionPlans.INFERNO, MinionPlans.inferno().key(1), MinionPlans.inferno().name(), ThemeTokens.TEXT,
                    "Fuel decides: see its menu", "", "", RankedPage.State.UNKNOWN, "Not ranked"));
        }
        for (var minion : MinionPlans.unknown()) {
            coins.add(new Row(UNKNOWN + minion.id(), minion.key(1), minion.name(), ThemeTokens.TEXT, "Amounts not known", "", "",
                    RankedPage.State.UNKNOWN, "Drops not known"));
        }
        tabs.add(coins);
        tabs.add(ranked("payback:", quick, Comparator.comparingDouble(plan -> plan.payback().orElse(Double.POSITIVE_INFINITY)),
                LITTLE * best.stream().filter(plan -> plan.within() && !plan.locked()).mapToDouble(Plan::coins).max().orElse(0)));
        tabs.add(skills(best));
        tabs.add(slot());
    }

    @Override
    public String facts() {
        read();
        var facts = new StringJoiner(" · ");
        facts.add("emptied every " + MinionDetails.every(plans.wish.hours()));
        if (Double.isFinite(plans.wish.budget())) facts.add("up to " + Format.shortNumber(plans.wish.budget()) + " each");
        facts.add(plans.npc ? "NPC prices" : "after tax");
        return facts.toString();
    }

    @Override
    public List<Element> summary() {
        read();
        // A plan without prices would call every minion worthless.
        if (plans.npc) return List.of();
        if (source.prices().bazaarSell("ENCHANTED_COBBLESTONE").isEmpty()) return List.of(Ui.hint("No Bazaar prices yet"));
        return FairPrice.bazaarNote(source.prices(), source.now()).map(note -> List.of(Ui.hint(note))).orElse(List.of());
    }

    @Override public List<String> tabs() { return List.of("Coins", "Payback", "Skill XP", "Next slot"); }

    @Override
    public List<Row> rows(int tab) {
        read();
        return tabs.get(tab);
    }

    @Override
    public String nothing(int tab) {
        if (tab != SLOT) return "No minion data";
        return crafted.nextSlot().isEmpty() ? "You have every slot from crafts" : "Open /craftedminions once";
    }

    @Override
    public Optional<String> start() {
        return rows(COINS).stream().map(Row::id).filter(id -> !id.equals(SETUP)).findFirst();
    }

    private Row setup() {
        return new Row(SETUP, "minecraft:comparator", "Your setup", ThemeTokens.TEXT, "Emptied every " + MinionDetails.every(plans.wish.hours()), "", "", RankedPage.State.READY, "");
    }

    private List<Row> ranked(String prefix, List<Plan> all, Comparator<Plan> order, double least) {
        var rows = new ArrayList<Row>(List.of(setup()));
        var sorted = all.stream().sorted(order.thenComparing(plan -> plan.minion().name())).toList();
        for (var plan : sorted) if (!plan.locked() && plan.within() && plan.coins() >= least) rows.add(row(prefix, plan, "Best first"));
        for (var plan : sorted) if (!plan.locked() && !plan.within() && plan.price() != null) rows.add(row(prefix, plan, "Save up for"));
        for (var plan : sorted) if (plan.locked()) rows.add(row(prefix, plan, "Unlock first"));
        // A first tier is paid back in an hour and then earns nothing worth a slot.
        for (var plan : sorted) if (!plan.locked() && plan.within() && plan.coins() < least) rows.add(row(prefix, plan, "Earns little"));
        for (var plan : sorted) if (!plan.locked() && plan.price() == null) rows.add(row(prefix, plan, "No price"));
        return rows;
    }

    private Row row(String prefix, Plan plan, String group) {
        String id = prefix + plan.minion().id();
        shown.put(id, plan);
        return new Row(id, plan.minion().key(plan.setup().tier()), name(plan), ThemeTokens.TEXT, note(plan),
                "+" + Format.shortNumber(plan.coins()) + "/day", price(plan), state(plan), group);
    }

    static String name(Plan plan) { return plan.minion().name() + " " + Format.roman(plan.setup().tier()); }

    private static RankedPage.State state(Plan plan) {
        if (plan.locked() || !plan.within()) return RankedPage.State.MISSING;
        return plan.need() != null && plan.need().state() == AccessoryNeed.State.UNKNOWN && !plan.price().bought()
                ? RankedPage.State.UNKNOWN : RankedPage.State.READY;
    }

    private String note(Plan plan) {
        if (plan.locked()) return plan.need().text() + (plan.need().progress().isEmpty() ? "" : " · " + plan.need().progress());
        var note = new StringJoiner(" · ");
        String extras = details.extras(plan);
        if (!extras.isEmpty()) note.add(extras);
        if (plans.market(plan, source.slots()).filter(market -> market.share() >= MinionPlans.SLOW).isPresent()) note.add("sells slowly");
        if (plan.day().fullAfter() < plans.wish.hours()) note.add("full in " + MinionDetails.hours(plan.day().fullAfter()));
        return note.toString();
    }

    private static String price(Plan plan) {
        if (plan.cost().isEmpty()) return "No price";
        String coins = Format.shortNumber(plan.cost().getAsDouble());
        if (plan.price().found()) return coins + " + Tier I";
        // The cost stands in the details: beside it there was no room for the setup.
        return plan.payback().isPresent() ? "back in " + MinionDetails.days(plan.payback().getAsDouble()) : coins;
    }

    private List<Row> skills(List<Plan> all) {
        var rows = new ArrayList<Row>(List.of(setup()));
        for (String skill : SKILLS) {
            var some = all.stream().filter(plan -> !plan.locked()).map(plan -> Map.entry(plan, MinionPlans.xp(plan.day()).getOrDefault(skill, 0.0)))
                    .filter(entry -> entry.getValue() >= 1).sorted(Comparator.comparingDouble((Map.Entry<Plan, Double> entry) -> -entry.getValue())).toList();
            for (var entry : some) {
                var plan = entry.getKey();
                // Tarantulas give Combat XP and, by their iron, a little Mining XP: listed where most of it goes.
                if (MinionPlans.xp(plan.day()).values().stream().anyMatch(xp -> xp > entry.getValue())) continue;
                String id = "xp:" + plan.minion().id();
                shown.put(id, plan);
                rows.add(new Row(id, plan.minion().key(plan.setup().tier()), name(plan), ThemeTokens.TEXT,
                        "+" + Format.shortNumber(plan.coins()) + " coins", "+" + Format.shortNumber(entry.getValue()) + " XP/day",
                        price(plan), state(plan), skill));
            }
        }
        return rows;
    }

    private List<Row> slot() {
        var rows = new ArrayList<Row>();
        var slot = crafted.nextSlot();
        if (path.isEmpty() || slot.isEmpty() || path.get().steps().isEmpty()) return rows;
        boolean sure = path.get().complete() && crafted.counted();
        rows.add(new Row(NEXT, "minecraft:chest", "Next minion slot", ThemeTokens.TEXT, "at " + slot.get().at() + " unique crafts",
                slot.get().remaining() + (slot.get().remaining() == 1 ? " craft" : " crafts"),
                sure ? Format.shortNumber(path.get().coins()) : "", RankedPage.State.READY, ""));
        int number = 0;
        for (var step : path.get().steps()) {
            var minion = MinionTable.find(step.minion()).orElseThrow();
            String id = "craft:" + minion.key(step.tier());
            crafts.put(id, step);
            rows.add(new Row(id, minion.key(step.tier()), step.minion() + " " + Format.roman(step.tier()), ThemeTokens.TEXT,
                    step.ready() ? "You have everything" : details.parts(step), ++number + ".",
                    step.ready() ? "" : Format.coins(step.coins().orElse(0)), RankedPage.State.READY, "Cheapest crafts, in this order"));
        }
        return rows;
    }

    @Override
    public List<Element> details(String id) {
        read();
        if (id.equals(SETUP)) return setupDetails();
        if (id.equals(NEXT)) return details.slot(crafted, path.orElse(null));
        if (crafts.containsKey(id)) return details.craft(crafts.get(id));
        var unknown = unknown(id);
        if (id.equals(UNKNOWN + MinionPlans.INFERNO)) return details.inferno(source.settings().get(INFERNO_CARD));
        if (unknown.isPresent()) return details.unknown(unknown.get());
        var plan = shown.get(id);
        return plan == null ? List.of() : details.of(plan);
    }

    private static Optional<MinionTable.Minion> unknown(String id) {
        if (id.equals(UNKNOWN + MinionPlans.INFERNO)) return Optional.of(MinionPlans.inferno());
        return MinionPlans.unknown().stream().filter(minion -> id.equals(UNKNOWN + minion.id())).findFirst();
    }

    private List<Element> setupDetails() {
        var body = new ArrayList<Element>();
        body.add(Ui.header("minecraft:comparator", "Your setup", Element.EMPTY));
        body.add(Ui.row("You empty them", "every " + MinionDetails.every(plans.wish.hours())));
        body.add(Ui.row("Budget for one", Double.isFinite(plans.wish.budget()) ? Format.shortNumber(plans.wish.budget()) : "No limit"));
        body.add(Ui.row("Fuel", word(MinionPlanner.FUEL)));
        body.add(Ui.row("Upgrades", word(MinionPlanner.UPGRADES)));
        body.add(Ui.row("Items sold", plans.npc ? "To an NPC" : source.settings().get(MinionStorage.PRICE).equals("bazaar_buy")
                ? "By sell offer" : "At once"));
        AccessoryDetails.note(body, "/sbu minions 20m sets a budget, auto goes back to your purse and bank.");
        AccessoryDetails.note(body, "Counted with you away from the island. A dearer tier has to beat a cheaper one within "
                + source.settings().get(MinionPlanner.PATIENCE) + " days.");
        if (plans.npc) AccessoryDetails.note(body, "Costs are what the materials would bring at an NPC.");
        return body;
    }

    private String word(Setting<String> setting) {
        return switch (source.settings().get(setting)) {
            case "auto" -> "Best";
            case "none" -> "No";
            case "lava" -> "Lava";
            case "magma" -> "Magma";
            case "plasma" -> "Plasma";
            case "compactor" -> "Compactor";
            default -> "Compactor + Diamonds";
        };
    }

    @Override
    public List<Action> actions(String id) {
        read();
        if (id.equals(SETUP)) {
            return List.of(turn("Upgrades", MinionPlanner.UPGRADES, MinionPlanner.SETS), turn("Fuel", MinionPlanner.FUEL, MinionPlanner.FUELS),
                    turn("How often", MinionPlanner.EMPTY, MinionPlanner.EVERY).asMain());
        }
        var unknown = unknown(id);
        if (unknown.isPresent()) return List.of(Action.local("Wiki", () -> source.wiki(unknown.get().name())).asMain());
        var step = crafts.get(id);
        var plan = shown.get(id);
        if (step == null && plan == null) return List.of();
        var minion = plan != null ? plan.minion() : MinionTable.find(step.minion()).orElseThrow();
        int tier = plan != null ? plan.setup().tier() : step.tier();
        var actions = new ArrayList<Action>();
        actions.add(Action.local("Wiki", () -> source.wiki(minion.name())));
        String key = minion.key(tier);
        String name = minion.name() + " " + Format.roman(tier);
        String list = source.settings().get(ShoppingList.ITEMS);
        if (source.settings().get(LIST)) actions.add(Action.local(ShoppingListBook.lists(list, key, name) ? "Take off list" : "Add to list", () ->
                ShoppingListBook.toggle(source.settings().get(ShoppingList.ITEMS), key, name, 1)
                        .ifPresent(next -> source.settings().set(ShoppingList.ITEMS, next.text()))));
        actions.add(Action.command(new MenuButton("minion_recipe", "Recipe", "minecraft:crafting_table", "viewrecipe " + key,
                MenuButtons.State.NORMAL, false)).asMain());
        return actions;
    }

    private Action turn(String label, Setting<String> setting, List<String> choices) {
        return Action.local(label, () -> source.settings().set(setting,
                choices.get((choices.indexOf(source.settings().get(setting)) + 1) % choices.size())));
    }
}
