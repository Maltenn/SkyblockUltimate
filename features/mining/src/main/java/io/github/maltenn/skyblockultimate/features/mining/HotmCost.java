package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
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
                        .map(m -> panel(m, values, plans, settings.get(LEVELS).intValue(), settings.get(TOOLTIP), perkRows))
                        .orElse(Element.EMPTY)));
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

    /**
     * The rows of each perk, kept while its plan is the same. They also follow both settings and, for "Afford",
     * every balance: one that changes makes all rows again.
     */
    private static final class PerkRows {
        /** More than the tree has perks. */
        private static final int LIMIT = 256;

        private record Known(Plan plan, List<Element> rows) {}

        private final Map<String, Known> known = new HashMap<>();
        private Map<String, Long> balances = Map.of();
        private int levels;
        private boolean details;

        private void basis(Map<String, Long> balances, int levels, boolean details) {
            if (levels == this.levels && details == this.details && balances.equals(this.balances)) return;
            known.clear();
            this.balances = balances;
            this.levels = levels;
            this.details = details;
        }

        private List<Element> of(String name, Plan plan, String currency) {
            Known before = known.get(name);
            if (before != null && before.plan == plan) return before.rows;
            if (known.size() >= LIMIT) known.clear();
            List<Element> rows = new ArrayList<>(3);
            String next = plan.next() == null ? "Max" : format(plan.next().amount());
            String max = plan.known() ? amounts(plan.remaining(), currency) : "unknown";
            rows.add(Ui.row(name, next + "/" + max));
            if (details && plan.known()) {
                rows.add(Ui.row("Spent", amounts(plan.paid(), currency) + " (" + plan.percent() + ")"));
                int count = Math.min(levels, plan.remaining().size());
                if (count > 0) {
                    rows.add(Ui.row("Next " + count, amounts(plan.remaining().subList(0, count), currency)
                            + affordable(plan, balances)));
                }
            }
            known.put(name, new Known(plan, rows));
            return rows;
        }
    }

    private static String affordable(Plan plan, Map<String, Long> balances) {
        String count = plan.affordable(balances);
        return count.equals("?") ? "" : " · you can afford " + count;
    }

    static Element panel(Menu menu, ValueReader values, Map<String, Plan> plans, int levels, boolean details) {
        return panel(menu, values, plans, levels, details, new PerkRows());
    }

    private static Element panel(Menu menu, ValueReader values, Map<String, Plan> plans, int levels, boolean details,
                                 PerkRows perkRows) {
        Map<String, Long> balances = new LinkedHashMap<>();
        values.get(Hotm.TOKENS).ifPresent(n -> balances.put(HotmCosts.TOKEN, n));
        for (Powder.Type type : Powder.Type.values()) {
            values.get(type.amount()).ifPresent(n -> balances.put(type.currency(), n));
        }
        perkRows.basis(balances, levels, details);
        Map<String, List<Element>> groups = new LinkedHashMap<>();
        for (var item : menu.items()) {
            Plan plan = plans.get(HotmCosts.key(item.name().strip()));
            if (plan == null) {
                continue;
            }
            if (!plan.known() && plan.next() == null) {
                if (details && HotmCosts.RULES.containsKey(plan.name())) {
                    groups.computeIfAbsent("Unknown", key -> new ArrayList<>()).add(Ui.row(item.name(), "cost not known"));
                }
                continue;
            }
            if (plan.next() == null && !details) {
                continue;
            }
            String currency = plan.next() == null ? "Maxed" : plan.next().currency();
            groups.computeIfAbsent(currency, key -> new ArrayList<>())
                    .addAll(perkRows.of(item.name(), plan, currency));
        }
        List<Element> rows = new ArrayList<>();
        PerkGoals.rows(values, rows, true);
        if (rows.isEmpty() && !groups.isEmpty()) rows.add(Ui.row("Pin a perk", "/sbu perk <name>"));
        if (details && menu.item("Reset Heart of the Mountain").isPresent()) {
            rows.add(Ui.row("Reset gives back", "Without the Core"));
            refundParts(values, plans).forEach((label, amount) -> rows.add(Ui.row(label, amount.equals("?") ? "Open every page once" : amount)));
        }
        groups.forEach((currency, costs) -> {
            Long have = balances.get(currency);
            boolean priced = !currency.equals("Maxed") && !currency.equals("Unknown");
            rows.add(Ui.row(currency, priced && have != null ? "Have " + format(have) : ""));
            rows.addAll(costs);
        });
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Next / To max"), rows);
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
            return format(sums.get(currency));
        }
        var text = new StringJoiner(" + ");
        sums.forEach((name, sum) -> text.add(format(sum) + " " + name.split(" ")[0]));
        return text.toString();
    }

    static String format(long amount) {
        return MiningTab.grouped(amount);
    }
}
