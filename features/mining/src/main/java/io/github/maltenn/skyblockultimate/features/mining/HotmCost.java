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
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.hotm_cost")
public final class HotmCost implements Feature {
    public static final Setting<Long> LEVELS = Setting.wholeNumber("mining.hotm_cost.levels", 10, 1, 200);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("mining.hotm_cost.tooltip", true);
    public static final ValueKey<String> REFUND = ValueKey.of("mining.hotm_refund", String.class);
    public static final ValueKey<String> CHEAPEST = ValueKey.of("mining.hotm_cheapest", String.class);
    public static final ValueKey<String> MISMATCH = ValueKey.of("mining.hotm_cost_mismatch", String.class);

    private final Map<Powder.Type, ValuePublisher<Long>> spent = new EnumMap<>(Powder.Type.class);
    private final Map<Powder.Type, ValuePublisher<Long>> remaining = new EnumMap<>(Powder.Type.class);
    private final Map<String, Plan> plans = new LinkedHashMap<>();
    private PerkGoals goals;
    private ValuePublisher<String> refund;
    private ValuePublisher<String> cheapest;
    private ValuePublisher<String> mismatch;

    @Override
    public void activate(FeatureContext context) {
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
                        .map(m -> panel(m, values, plans, settings.get(LEVELS).intValue(), settings.get(TOOLTIP)))
                        .orElse(Element.EMPTY)));
    }

    private void update(Values values) {
        plans.clear();
        values.get(Hotm.TREE).ifPresent(tree -> tree.perks().values().forEach(perk ->
                plans.put(HotmCosts.key(perk.name()), HotmCosts.plan(perk))));
        for (Powder.Type type : Powder.Type.values()) {
            total(plans, type, false, true).ifPresentOrElse(spent.get(type)::set, spent.get(type)::clear);
            total(plans, type, true, true).ifPresentOrElse(remaining.get(type)::set, remaining.get(type)::clear);
        }
        goals.refresh();
        String differences = plans.values().stream().map(Plan::mismatch).filter(s -> !s.isEmpty()).sorted()
                .collect(Collectors.joining("\n"));
        mismatch.set(differences.isEmpty() ? "?" : differences);
        cheapest.set(HotmCosts.cheapest(plans));
        publishRefund(values);
    }

    // Don't present a partial page as a whole-tree balance.
    private static Optional<Long> total(Map<String, Plan> plans, Powder.Type type, boolean future,
                                        boolean includeCore) {
        for (var entry : HotmCosts.RULES.entrySet()) {
            if (entry.getKey().equals(HotmCosts.CORE) ? includeCore : entry.getValue().powder().equals(type.label())) {
                Plan plan = plans.get(entry.getKey());
                if (plan == null || !plan.known()) {
                    return Optional.empty();
                }
            }
        }
        return Optional.of(plans.values().stream().filter(p -> includeCore || !p.name().equals(HotmCosts.CORE))
                .flatMap(p -> (future ? p.remaining() : p.paid()).stream())
                .filter(c -> c.currency().equals(type.label() + " Powder")).mapToLong(Cost::amount).sum());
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

    static Element panel(Menu menu, ValueReader values, Map<String, Plan> plans, int levels, boolean details) {
        Map<String, Long> balances = new LinkedHashMap<>();
        values.get(Hotm.TOKENS).ifPresent(n -> balances.put(HotmCosts.TOKEN, n));
        for (Powder.Type type : Powder.Type.values()) {
            values.get(type.amount()).ifPresent(n -> balances.put(type.label() + " Powder", n));
        }
        Map<String, List<Element>> groups = new LinkedHashMap<>();
        for (var item : menu.items()) {
            Plan plan = plans.get(HotmCosts.key(item.name().strip()));
            if (plan == null) {
                continue;
            }
            if (!plan.known() && plan.next() == null) {
                if (details && HotmCosts.RULES.containsKey(plan.name())) {
                    groups.computeIfAbsent("Unknown", key -> new ArrayList<>()).add(Ui.row(item.name(), "?"));
                }
                continue;
            }
            if (plan.next() == null && !details) {
                continue;
            }
            String currency = plan.next() == null ? "Maxed" : plan.next().currency();
            List<Element> rows = groups.computeIfAbsent(currency, key -> new ArrayList<>());
            String next = plan.next() == null ? "Max" : format(plan.next().amount());
            String max = plan.known() ? amounts(plan.remaining(), currency) : "?";
            rows.add(Ui.row(item.name(), next + "/" + max));
            if (details && plan.known()) {
                rows.add(Ui.row("Spent", amounts(plan.paid(), currency) + " (" + plan.percent() + ")"));
                int count = Math.min(levels, plan.remaining().size());
                if (count > 0) {
                    rows.add(Ui.row("Next " + count, amounts(plan.remaining().subList(0, count), currency)
                            + " · Afford " + plan.affordable(balances)));
                }
            }
        }
        List<Element> rows = new ArrayList<>();
        PerkGoals.rows(values, rows, true);
        if (rows.isEmpty() && !groups.isEmpty()) rows.add(Ui.row("Pin", "/sbu perk <name>"));
        if (details && menu.item("Reset Heart of the Mountain").isPresent()) {
            rows.add(Ui.row("Reset refund", "Core excluded"));
            refundParts(values, plans).forEach((label, amount) -> rows.add(Ui.row(label, amount)));
        }
        groups.forEach((currency, costs) -> {
            Long have = balances.get(currency);
            boolean priced = !currency.equals("Maxed") && !currency.equals("Unknown");
            rows.add(Ui.row(currency, priced ? "Have " + (have == null ? "?" : format(have)) : ""));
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
        return sums.entrySet().stream().map(e -> format(e.getValue()) +
                (sums.size() == 1 && e.getKey().equals(currency) ? "" : " " + e.getKey().split(" ")[0]))
                .collect(Collectors.joining(" + "));
    }

    static String format(long amount) {
        return String.format(Locale.ROOT, "%,d", amount);
    }
}
