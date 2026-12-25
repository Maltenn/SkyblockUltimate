package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.mining.HotmCosts.Plan;
import io.github.maltenn.skyblockultimate.features.mining.HotmPerk.Cost;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.hotm_cost")
public final class HotmCost implements Feature {
    public static final Setting<Long> LEVELS = Setting.wholeNumber("mining.hotm_cost.levels", 10, 1, 200);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("mining.hotm_cost.tooltip", true);
    public static final ValueKey<String> REFUND = ValueKey.of("mining.hotm_refund", String.class);
    public static final ValueKey<String> CHEAPEST = ValueKey.of("mining.hotm_cheapest", String.class);
    public static final ValueKey<String> MISMATCH = ValueKey.of("mining.hotm_cost_mismatch", String.class);

    private static final Map<Powder.Type, String[]> PERKS = perks();

    private final Map<Powder.Type, ValuePublisher<Long>> spent = new EnumMap<>(Powder.Type.class);
    private final Map<Powder.Type, ValuePublisher<Long>> remaining = new EnumMap<>(Powder.Type.class);
    private final Map<String, Plan> plans = new LinkedHashMap<>();
    /** A plan follows from its perk alone, so one stays while its perk is equal. */
    private final Map<String, Planned> planned = new HashMap<>();
    private final PerkRows perkRows = new PerkRows();

    private record Planned(HotmPerk perk, Plan plan, String priced) {}
    private PerkGoals goals;
    private ValuePublisher<String> refund;
    private ValuePublisher<String> cheapest;
    private ValuePublisher<String> mismatch;

    @Override
    public void activate(FeatureContext context) {
        HotmReading.READING.join(context);
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        for (Powder.Type type : Powder.Type.values()) {
            String suffix = type.name().toLowerCase(Locale.ROOT);
            spent.put(type, context.own(values.publish(ValueKey.of("mining.hotm_spent_" + suffix, Long.class))));
            remaining.put(type, context.own(values.publish(ValueKey.of("mining.hotm_to_max_" + suffix, Long.class))));
        }
        refund = context.own(values.publish(REFUND));
        cheapest = context.own(values.publish(CHEAPEST));
        mismatch = context.own(values.publish(MISMATCH));
        goals = new PerkGoals(context, plans);
        update(values);
        context.own(values.observe(Hotm.TREE, ignored -> update(values)));
        context.own(values.observe(Hotm.SPENT, ignored -> publishRefund(values)));
        // ItemReader requires a SkyBlock id, which plain menu icons lack.
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                contents.menu().filter(m -> "heart_of_the_mountain".equals(m.type()))
                        .map(m -> panel(m, values, plans, perkRows))
                        .orElse(Element.EMPTY)));
        context.own(context.service(MenuPanels.class).addHover(context.featureId(), (menu, item, shift) ->
                settings.get(TOOLTIP) && "heart_of_the_mountain".equals(menu.type())
                        ? hover(item, values, plans, settings.get(LEVELS).intValue()) : Element.EMPTY));
    }

    private void update(Values values) {
        plans.clear();
        values.get(Hotm.TREE).ifPresent(tree -> tree.perks().values().forEach(perk -> {
            String key = HotmCosts.key(perk.name());
            Planned known = planned.get(key);
            if (known == null || !known.perk.equals(perk)) {
                Plan plan = HotmCosts.plan(perk);
                known = new Planned(perk, plan, HotmCosts.priced(plan));
                planned.put(key, known);
            }
            plans.put(key, known.plan);
        }));
        planned.keySet().retainAll(plans.keySet());
        for (Powder.Type type : Powder.Type.values()) {
            total(plans, type, false, true).ifPresentOrElse(spent.get(type)::set, spent.get(type)::clear);
            total(plans, type, true, true).ifPresentOrElse(remaining.get(type)::set, remaining.get(type)::clear);
        }
        goals.refresh();
        String differences = plans.values().stream().map(Plan::mismatch).filter(s -> !s.isEmpty()).sorted()
                .collect(Collectors.joining("\n"));
        mismatch.set(differences.isEmpty() ? "?" : differences);
        cheapest.set(cheapest());
        publishRefund(values);
    }

    private String cheapest() {
        List<Planned> priced = new ArrayList<>(planned.size());
        for (Planned perk : planned.values()) {
            if (!perk.priced.isEmpty()) priced.add(perk);
        }
        if (priced.isEmpty()) return "?";
        priced.sort(Comparator.comparingLong((Planned p) -> p.plan.next().amount()).thenComparing(p -> p.plan.name()));
        var lines = new StringJoiner("\n");
        for (Planned perk : priced) {
            lines.add(perk.priced);
        }
        return lines.toString();
    }

    // Don't present a partial page as a whole-tree balance.
    private static Optional<Long> total(Map<String, Plan> plans, Powder.Type type, boolean future,
                                        boolean includeCore) {
        if (includeCore && !known(plans, HotmCosts.CORE)) return Optional.empty();
        String[] names = PERKS.get(type);
        for (String name : names) {
            if (!known(plans, name)) return Optional.empty();
        }
        long sum = 0;
        for (Plan plan : plans.values()) {
            if (!includeCore && plan.name().equals(HotmCosts.CORE)) continue;
            for (Cost cost : future ? plan.remaining() : plan.paid()) {
                if (cost.currency().equals(type.currency())) sum += cost.amount();
            }
        }
        return Optional.of(sum);
    }

    private static boolean known(Map<String, Plan> plans, String name) {
        Plan plan = plans.get(name);
        return plan != null && plan.known();
    }

    /** The perks bought with each powder, without the core. The rules never change, so neither do these. */
    private static Map<Powder.Type, String[]> perks() {
        Map<Powder.Type, String[]> perks = new EnumMap<>(Powder.Type.class);
        for (Powder.Type type : Powder.Type.values()) {
            perks.put(type, HotmCosts.RULES.entrySet().stream()
                    .filter(e -> !e.getKey().equals(HotmCosts.CORE) && e.getValue().powder().equals(type.label()))
                    .map(Map.Entry::getKey).sorted().toArray(String[]::new));
        }
        return perks;
    }

    private void publishRefund(Values values) {
        refund.set(refundParts(values, plans).entrySet().stream()
                .map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(", ")));
    }

    private static Map<String, String> refundParts(ValueReader values, Map<String, Plan> plans) {
        Map<String, String> parts = new LinkedHashMap<>();
        for (Powder.Type type : Powder.Type.values()) {
            parts.put(type.label(), total(plans, type, false, false).map(HotmCost::format).orElse("?"));
        }
        parts.put("Tokens", values.get(Hotm.SPENT).map(HotmCost::format).orElse("?"));
        return parts;
    }

    /** The row of each perk, kept while its plan is the same. */
    private static final class PerkRows {
        /** More than the tree has perks. */
        private static final int LIMIT = 256;

        private record Known(Plan plan, Element row) {}

        private final Map<String, Known> known = new HashMap<>();

        private Element of(String name, Plan plan, String currency) {
            Known before = known.get(name);
            if (before != null && before.plan == plan) return before.row;
            if (known.size() >= LIMIT) known.clear();
            String next = MiningTab.compact(plan.next().amount());
            Element row = Ui.row(name, plan.known() && plan.remaining().size() > 1
                    ? next + " · " + amounts(plan.remaining(), currency) : next);
            known.put(name, new Known(plan, row));
            return row;
        }
    }

    private static Map<String, Long> balances(ValueReader values) {
        Map<String, Long> balances = new LinkedHashMap<>();
        values.get(Hotm.TOKENS).ifPresent(n -> balances.put(HotmCosts.TOKEN, n));
        for (Powder.Type type : Powder.Type.values()) {
            values.get(type.amount()).ifPresent(n -> balances.put(type.currency(), n));
        }
        return balances;
    }

    static Element panel(Menu menu, ValueReader values, Map<String, Plan> plans) {
        return panel(menu, values, plans, new PerkRows());
    }

    private static Element panel(Menu menu, ValueReader values, Map<String, Plan> plans, PerkRows perkRows) {
        Map<String, Long> balances = balances(values);
        Map<String, List<Element>> groups = new LinkedHashMap<>();
        for (var item : menu.items()) {
            Plan plan = plans.get(HotmCosts.key(item.name().strip()));
            if (plan == null || plan.next() == null) continue;
            String currency = plan.next().currency();
            groups.computeIfAbsent(currency, key -> new ArrayList<>()).add(perkRows.of(item.name(), plan, currency));
        }
        List<Element> rows = new ArrayList<>();
        PerkGoals.rows(values, rows, true);
        boolean pinned = !rows.isEmpty();
        groups.forEach((currency, costs) -> {
            Long have = balances.get(currency);
            rows.add(have == null ? Ui.header(currency) : Ui.header(currency, Ui.value("Have " + MiningTab.compact(have))));
            rows.addAll(costs);
        });
        if (!pinned && !groups.isEmpty()) rows.add(Ui.hint("/sbu perk <name> pins a goal"));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Next level · to max"), rows);
    }

    /** What the panel has no room for, beside the perk the pointer rests on. */
    static Element hover(MenuItem item, ValueReader values, Map<String, Plan> plans, int levels) {
        List<Element> rows = new ArrayList<>();
        if (item.name().strip().equals("Reset Heart of the Mountain")) {
            refundParts(values, plans).forEach((label, amount) -> {
                if (!amount.equals("?")) rows.add(Ui.row(label, amount));
            });
            if (rows.isEmpty()) return Element.EMPTY;
            rows.add(Ui.hint("The Core stays"));
            return Ui.card(Ui.header("Reset gives back"), rows);
        }
        Plan plan = plans.get(HotmCosts.key(item.name().strip()));
        if (plan == null || !plan.known()) return Element.EMPTY;
        String currency = plan.next() == null ? "" : plan.next().currency();
        int count = Math.min(levels, plan.remaining().size());
        if (count > 0) {
            rows.add(Ui.row("Next " + count + (count == 1 ? " level" : " levels"),
                    amounts(plan.remaining().subList(0, count), currency)));
            String afford = plan.affordable(balances(values));
            if (!afford.equals("?")) rows.add(Ui.row("You can afford", afford + (afford.equals("1") ? " level" : " levels")));
        }
        String percent = plan.percent();
        rows.add(Ui.row("Spent", amounts(plan.paid(), currency) + (percent.equals("?") ? "" : " · " + percent)));
        return Ui.card(Ui.header(item.name().strip()), rows);
    }

    private static String amounts(List<Cost> steps, String currency) {
        Map<String, Long> sums = new LinkedHashMap<>();
        for (Cost step : steps) {
            if (step.amount() > 0) {
                sums.merge(step.currency(), step.amount(), Long::sum);
            }
        }
        if (sums.isEmpty()) {
            return "0";
        }
        if (sums.size() == 1 && sums.containsKey(currency)) {
            return MiningTab.compact(sums.get(currency));
        }
        var text = new StringJoiner(" + ");
        sums.forEach((name, sum) -> text.add(MiningTab.compact(sum) + " " + name.split(" ")[0]));
        return text.toString();
    }

    static String format(long amount) {
        return MiningTab.grouped(amount);
    }
}
