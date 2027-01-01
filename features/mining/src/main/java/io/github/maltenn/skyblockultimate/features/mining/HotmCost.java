package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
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
import java.util.IdentityHashMap;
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
    /** Costs of the perk under the pointer. */
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("mining.hotm_cost.tooltip", true);
    /** What the tree should be good at. Nothing is planned until the player picks a job. */
    public static final Setting<String> JOB = Setting.choice("mining.hotm_cost.job", "none",
            "none", "mithril", "chests", "gemstones", "tunnels", "mineshafts");
    public static final ValueKey<String> REFUND = ValueKey.of("mining.hotm_refund", String.class);
    public static final ValueKey<String> CHEAPEST = ValueKey.of("mining.hotm_cheapest", String.class);
    public static final ValueKey<String> MISMATCH = ValueKey.of("mining.hotm_cost_mismatch", String.class);

    private static final Comparator<Plan> CHEAPEST_FIRST =
            Comparator.comparingLong((Plan p) -> p.next().amount()).thenComparing(Plan::name);
    private static final String TYPE = "heart_of_the_mountain";
    private static final String RESET = "Reset Heart of the Mountain";
    private static final Map<Powder.Type, String[]> PERKS = perks();

    private final Map<Powder.Type, ValuePublisher<Long>> spent = new EnumMap<>(Powder.Type.class);
    private final Map<Powder.Type, ValuePublisher<Long>> remaining = new EnumMap<>(Powder.Type.class);
    private final Map<String, Plan> plans = new LinkedHashMap<>();
    /** A plan follows from its perk alone, so one stays while its perk is equal. */
    private final Map<String, Planned> planned = new HashMap<>();
    private List<Plan> ranked = List.of();
    /** Counts whatever the panel and the cards show: plans, balances, goals and spent tokens. */
    private int version;
    private PanelState shown;
    private Element shownPanel = Element.EMPTY;
    /** The card of each perk, made when the pointer first rests on it and kept while what it shows is the same. */
    private final Map<String, Element> hovers = new HashMap<>();
    private HoverState hoverState;

    private record Planned(HotmPerk perk, Plan plan, String priced) {}
    private record PanelState(int version, String job) {}
    private record HoverState(int version, int levels) {}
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
        context.own(values.observe(Hotm.SPENT, ignored -> {
            version++;
            publishRefund(values);
        }));
        context.own(values.observe(Hotm.TOKENS, ignored -> version++));
        context.own(values.observe(Hotm.TIER, ignored -> version++));
        for (Powder.Type type : Powder.Type.values()) {
            context.own(values.observe(type.amount(), ignored -> version++));
            context.own(values.observe(type.goal(), ignored -> version++));
        }
        // ItemReader requires a SkyBlock id, which plain menu icons lack.
        MenuPanels panels = context.service(MenuPanels.class);
        context.own(panels.add(context.featureId(), contents ->
                contents.menu().filter(m -> TYPE.equals(m.type())).map(m -> kept(values, settings)).orElse(Element.EMPTY),
                element -> element == job ? Optional.of(PanelPart.local(() ->
                        settings.set(JOB, nextJob(settings.get(JOB))))) : Optional.ofNullable(perks.get(element)).map(name -> PanelPart.card(
                        shift -> card(name, values, settings.get(LEVELS).intValue())))));
        SlotOverlays overlays = context.service(SlotOverlays.class);
        context.own(settings.onChange(JOB, ignored -> {
            panels.refresh();
            overlays.refreshMarks();
        }));
        context.own(overlays.addMenuSlots(context.featureId(), (item, menu) ->
                !TYPE.equals(menu.type()) || settings.get(JOB).equals("none") ? Optional.empty()
                        : Optional.ofNullable(marks(values, settings).get(HotmCosts.key(item.name().strip())))));
        context.own(panels.addHover(context.featureId(), (menu, item, held) ->
                !TYPE.equals(menu.type()) ? Element.EMPTY : RESET.equals(item.name().strip()) ? returns(values, plans)
                        : settings.get(TOOLTIP)
                        ? card(item.name(), values, settings.get(LEVELS).intValue()) : Element.EMPTY));
    }

    /** The perk of each line of the panel, for the pointer. */
    private final Map<Element, String> perks = new IdentityHashMap<>();

    /** The line that says the job, for a click. */
    private Element job = Element.EMPTY;
    private Map<String, SlotDecoration> marks = Map.of();

    private Element kept(ValueReader values, Settings settings) {
        var state = new PanelState(version, settings.get(JOB));
        if (!state.equals(shown)) {
            perks.clear();
            HotmTree.Job wanted = HotmTree.Job.of(state.job);
            // Before the first look at the tree there is nothing to plan with.
            job = plans.isEmpty() ? Element.EMPTY : Ui.chip(wanted == null ? "Plan for a job" : wanted.title, Tone.ACCENT);
            var advice = wanted == null ? null : advice(wanted, values).orElse(null);
            marks = marks(advice);
            shownPanel = panel(values, ranked, perks, job, wanted == null ? null
                    : new Planning(advice, HotmTree.levels(wanted, plans)));
            shown = state;
        }
        return shownPanel;
    }

    private Map<String, SlotDecoration> marks(ValueReader values, Settings settings) {
        kept(values, settings);
        return marks;
    }

    /** Green: unlock it now. Accent: it fits after a reset. */
    private static Map<String, SlotDecoration> marks(HotmTree.Advice advice) {
        if (advice == null) return Map.of();
        Map<String, SlotDecoration> marks = new HashMap<>();
        advice.missing().forEach(perk -> marks.put(perk, SlotDecoration.outline(0xFF8C7BFF)));
        advice.unlock().forEach(perk -> marks.put(perk, SlotDecoration.outline(0xFF55FF55)));
        return marks;
    }

    static String nextJob(String now) {
        List<String> jobs = JOB.choices();
        return jobs.get((jobs.indexOf(now) + 1) % jobs.size());
    }

    /** @param advice null while a part of the tree was never seen */
    record Planning(HotmTree.Advice advice, List<Plan> levels) {}

    /** Empty until the tier, the tokens and every perk of the plan were seen: a guess would send tokens the wrong way. */
    static Optional<HotmTree.Advice> advice(HotmTree.Job job, ValueReader values) {
        var perks = values.get(Hotm.TREE).map(Hotm.Tree::perks).orElse(Map.of());
        Long tier = values.get(Hotm.TIER).orElse(null);
        Long free = values.get(Hotm.TOKENS).orElse(null);
        if (tier == null || free == null) return Optional.empty();
        var unlocked = HotmTree.unlocked(perks);
        var advice = HotmTree.advise(job, tier.intValue(), free, free + HotmTree.tokens(unlocked), unlocked);
        for (String name : HotmTree.all().keySet()) {
            if (HotmTree.row(name) <= tier && !perks.containsKey(name)) return Optional.empty();
        }
        return Optional.of(advice);
    }

    private Element card(String name, ValueReader values, int levels) {
        Plan plan = plans.get(HotmCosts.key(name.strip()));
        if (plan == null) return Element.EMPTY;
        var state = new HoverState(version, levels);
        if (!state.equals(hoverState)) {
            hovers.clear();
            hoverState = state;
        }
        return hovers.computeIfAbsent(plan.name(), ignored -> hover(plan, balances(values), levels));
    }

    private void update(Values values) {
        version++;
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
        priced.sort(Comparator.comparing(Planned::plan, CHEAPEST_FIRST));
        ranked = priced.stream().map(Planned::plan).toList();
        if (priced.isEmpty()) return "?";
        var lines = new StringJoiner("\n");
        for (Planned perk : priced) {
            lines.add(perk.priced);
        }
        return lines.toString();
    }

    /** Every perk whose next level costs powder, the cheapest first. */
    static List<Plan> ranked(Map<String, Plan> plans) {
        return plans.values().stream().filter(p -> !HotmCosts.priced(p).isEmpty()).sorted(CHEAPEST_FIRST).toList();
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

    static Map<String, Long> balances(ValueReader values) {
        Map<String, Long> balances = new HashMap<>();
        values.get(Hotm.TOKENS).ifPresent(n -> balances.put(HotmCosts.TOKEN, n));
        for (Powder.Type type : Powder.Type.values()) {
            values.get(type.amount()).ifPresent(n -> balances.put(type.currency(), n));
        }
        return balances;
    }

    /** What one perk costs, for the card under the pointer. */
    static Element hover(Plan plan, Map<String, Long> balances, int levels) {
        List<Element> rows = new ArrayList<>();
        Cost next = plan.next();
        int left = plan.known() ? plan.remaining().size() : 0;
        String currency = next == null ? "" : next.currency();
        String affords = plan.affordable(balances);
        // A locked perk may still need a tier or the perk before it, so a spare token alone does not buy it,
        // unless its menu says that a click unlocks it.
        boolean affordable = left > 0 && (!plan.paid().isEmpty() || plan.unlockable())
                && !affords.equals("?") && !affords.equals("0");
        if (next != null) {
            rows.add(Ui.row("Next level", amounts(List.of(next), ""), !plan.mismatch().isEmpty() ? Tone.WARNING
                    : affordable ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        int ahead = Math.min(levels, left);
        if (ahead > 1 && ahead < left) {
            rows.add(Ui.row("Next " + ahead + " levels", amounts(plan.remaining().subList(0, ahead), currency)));
        }
        if (left > 1) rows.add(Ui.row("To max", amounts(plan.remaining(), currency)));
        if (!plan.paid().isEmpty()) {
            String percent = plan.percent();
            rows.add(Ui.row("Spent", amounts(plan.paid(), currency) + (percent.equals("?") ? "" : " · " + percent)));
        }
        if (affordable) {
            rows.add(Ui.row("You can afford", affords.equals("1") ? "1 level" : affords + " levels", Tone.SUCCESS));
        }
        if (!plan.mismatch().isEmpty()) {
            rows.add(Ui.hint("The game asks another price · the rest is an estimate"));
        } else if (!plan.known() && HotmCosts.RULES.containsKey(plan.name())) {
            rows.add(Ui.hint("Level not known yet"));
        }
        if (rows.isEmpty()) return Element.EMPTY;
        int level = plan.paid().size();
        return Ui.card(Ui.header(plan.name(), plan.known() ? Ui.value(level + "/" + (level + left)) : Element.EMPTY), rows);
    }

    /** What a reset gives back, for the card over the menu's button. */
    static Element returns(ValueReader values, Map<String, Plan> plans) {
        List<Element> rows = new ArrayList<>();
        var parts = refundParts(values, plans);
        parts.forEach((label, amount) -> {
            if (!amount.equals("?") && !amount.equals("0")) rows.add(Ui.symbolRow(label, amount));
        });
        if (parts.containsValue("?")) rows.add(Ui.hint("Open every page once for the rest"));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Reset gives back, without the Core"), rows);
    }

    /** The panel before a job is picked, without the line to pick one. */
    static Element panel(ValueReader values, List<Plan> ranked, Map<Element, String> perks) {
        return panel(values, ranked, perks, Element.EMPTY, null);
    }

    /** What the next levels cost and nothing else; {@code perks} takes the perk of each line for the pointer. */
    static Element panel(ValueReader values, List<Plan> ranked, Map<Element, String> perks, Element job, Planning planning) {
        List<Element> rows = new ArrayList<>();
        PerkGoals.rows(values, rows, true);
        Map<String, Long> balances = balances(values);
        for (Powder.Type type : Powder.Type.values()) {
            Long have = balances.get(type.currency());
            if (have != null) rows.add(Ui.itemRow(type.icon(), type.currency(), format(have)));
        }
        if (job != Element.EMPTY) rows.add(job);
        List<Plan> levels = ranked.subList(0, Math.min(5, ranked.size()));
        String title = "Cheapest next levels";
        if (planning != null) {
            levels = planning.levels.subList(0, Math.min(3, planning.levels.size()));
            title = "Level next";
            unlocks(planning.advice, values.get(Hotm.TREE).map(Hotm.Tree::perks).orElse(Map.of()), rows, perks);
        }
        if (!levels.isEmpty()) rows.add(Ui.hint(title));
        for (Plan plan : levels) {
            Cost next = plan.next();
            Element row = Ui.row(plan.name(), amounts(List.of(next), ""), !plan.mismatch().isEmpty() ? Tone.WARNING
                    : balances.getOrDefault(next.currency(), -1L) >= next.amount() ? Tone.SUCCESS : Tone.NEUTRAL);
            perks.put(row, plan.name());
            rows.add(row);
        }
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Heart of the Mountain"), rows);
    }

    private static void unlocks(HotmTree.Advice advice, Map<String, HotmPerk> tree, List<Element> rows, Map<Element, String> perks) {
        if (advice == null) {
            rows.add(Ui.hint("Scroll through the whole tree once"));
            return;
        }
        var unlock = advice.unlock();
        if (!unlock.isEmpty()) rows.add(Ui.hint("Unlock next"));
        for (String name : unlock.subList(0, Math.min(3, unlock.size()))) {
            Element row = Ui.row(tree.get(name).name(), name.equals(HotmCosts.CORE) ? "Free" : "1 token", Tone.SUCCESS);
            perks.put(row, name);
            rows.add(row);
        }
        int missing = advice.missing().size();
        if (missing > 0) rows.add(Ui.row("After a free reset", missing == 1 ? "1 more perk" : missing + " more perks"));
        else if (unlock.isEmpty()) rows.add(Ui.hint("Every perk for this is unlocked"));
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
