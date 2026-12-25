package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.foraging.HotfCosts.Plan;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.StringJoiner;
import java.util.stream.Collectors;

/** /hotf works on every island. See docs/game-state.md for per-pattern evidence. */
@RegisterFeature(id = "foraging.hotf")
public final class Hotf implements Feature {
    public static final Setting<Boolean> DISABLED_HIGHLIGHT = Setting.toggle("foraging.hotf.disabled_highlight", true);
    public static final ValueKey<String> ABILITY = ValueKey.of("foraging.hotf_ability", String.class);
    public static final ValueKey<Long> TOKENS = ValueKey.of("foraging.hotf_tokens", Long.class);
    public static final ValueKey<Long> SPENT = ValueKey.of("foraging.hotf_tokens_spent", Long.class);
    public static final ValueKey<Long> TIER = ValueKey.of("foraging.hotf_tier", Long.class);
    public static final ValueKey<Long> DISABLED = ValueKey.of("foraging.hotf_disabled", Long.class);
    public static final ValueKey<String> PERKS = ValueKey.of("foraging.hotf_perks", String.class);

    public static final ValueKey<Long> WHISPERS = ValueKey.of("foraging.whispers", Long.class);
    public static final ValueKey<Long> SPENT_WHISPERS = ValueKey.of("foraging.hotf_spent_whispers", Long.class);
    public static final ValueKey<Long> TO_MAX_WHISPERS = ValueKey.of("foraging.hotf_to_max_whispers", Long.class);
    public static final ValueKey<String> CHEAPEST = ValueKey.of("foraging.hotf_cheapest", String.class);
    public static final ValueKey<Long> CHEAPEST_COST = ValueKey.of("foraging.hotf_cheapest_cost", Long.class);
    public static final ValueKey<Long> AFFORDABLE = ValueKey.of("foraging.hotf_affordable", Long.class);
    public static final ValueKey<String> REFUND = ValueKey.of("foraging.hotf_refund", String.class);
    public static final ValueKey<String> COST_MISMATCH = ValueKey.of("foraging.hotf_cost_mismatch", String.class);
    public static final Setting<Long> LEVELS = Setting.wholeNumber("foraging.hotf.levels", 10, 1, 200);
    public static final Setting<Boolean> PANEL = Setting.toggle("foraging.hotf.panel", true);
    public static final Setting<Boolean> AFFORD_ALERT = Setting.toggle("foraging.hotf.afford_alert", false);
    public static final Setting<Boolean> HUD = Setting.toggle("foraging.hotf.hud", true);

    private static final String TYPE = "heart_of_the_forest";
    private static final String HEART = "Heart of the Forest";
    private static final List<String> LABELS = List.of("ability", "tokens", "spent", "tier", "refund", "balance", "time");
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern AVAILABLE = TextPattern.of("menu.foraging.hotf_tokens",
            "(?:Tokens?(?: of the Forest)?(?: Available)?|Available Tokens?): (?<n>\\d{1,3})",
            "Token of the Forest: 3",
            "Tokens of the Forest: 0");
    /** Source: no reference (SkyHanni HotfData.kt reads spent tokens from the Reset item instead); UNVERIFIED */
    static final TextPattern USED = TextPattern.of("menu.foraging.hotf_spent",
            "(?:Tokens?(?: of the Forest)? Spent|Spent Tokens?(?: of the Forest)?): (?<n>\\d{1,3})",
            "Tokens Spent: 9");
    private static final String NUMBER = "(?<n>\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})";
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern REFUND_LINE = TextPattern.of("menu.foraging.hotf_refund",
            "\\s*-\\s*" + NUMBER + " (?<currency>Tokens? of the Forest|Forest Whispers)",
            "- 9 Token of the Forest", "- 114,060 Forest Whispers",
            "  - 5 Token of the Forest",
            " - 114,060 Forest Whispers");
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern BALANCE = TextPattern.of("menu.foraging.hotf_whispers",
            "Forest Whispers: " + NUMBER, "Forest Whispers: 25,271");
    /** Source: SkyHanni TabWidget.kt; OBSERVED */
    static final TextPattern TAB = TextPattern.of("tab.foraging.whispers",
            "(?:Forest )?Whispers: (?<n>(?:\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})(?:\\.\\d+)?[kKmMbB]?)"
                    + "(?: \\(\\+[\\d,]+\\))?", "Whispers: 25,271", "Forest Whispers: 25,271",
            "Forest Whispers: 17.5k (+50)",
            "Whispers: 4.2k (+44)",
            "Whispers: 141 (+1)",
            "Whispers: 17k (+40)");
    /** Source: no reference (HotF tier line); UNVERIFIED */
    static final TextPattern RANK = TextPattern.of("menu.foraging.hotf_tier",
            "(?:Heart of the Forest )?(?:Tier|Level):? (?<n>\\d{1,3})(?:/\\d+)?", "Tier 7");
    /** Source: SkyHanni HotfData.kt; OBSERVED */
    static final TextPattern RESET = TextPattern.anchored("chat.foraging.hotf_reset", HEART,
            "\\s*(?:You have )?[Rr]eset your Heart of the Forest! Your Perks and Abilities have been reset\\.",
            "Reset your Heart of the Forest! Your Perks and Abilities have been reset.",
            "  You have reset your Heart of the Forest! Your Perks and Abilities have been reset.",
            " You have reset your Heart of the Forest! Your Perks and Abilities have been reset.");

    private Tracker tracker;
    private Triggers triggers;
    private ValuePublisher<String> ability;
    private ValuePublisher<String> perks;
    private ValuePublisher<Long> tokens;
    private ValuePublisher<Long> spent;
    private ValuePublisher<Long> tier;
    private ValuePublisher<Long> disabled;
    private boolean identified;
    private boolean pendingReset;
    private final Map<String, String> fields = new LinkedHashMap<>();
    private ValuePublisher<Long> whispers;
    private ValuePublisher<Long> spentWhispers;
    private ValuePublisher<Long> toMaxWhispers;
    private ValuePublisher<String> cheapest;
    private ValuePublisher<Long> cheapestCost;
    private ValuePublisher<Long> affordable;
    private ValuePublisher<String> refund;
    private ValuePublisher<String> costMismatch;
    private Settings settings;
    private Alerts alerts;
    private Values values;
    private InstantSource clock;
    private long balance = -1;
    /** The upgrade last announced. A warp reads the same balance again, which is no news. */
    private static final Kept<String[]> KEPT = new Kept<>(() -> new String[1]);
    private String[] notified;
    private List<Plan> ranked = List.of();
    private final Map<String, Plan> plans = new LinkedHashMap<>();
    private final Map<String, HotfLearn> learning = new LinkedHashMap<>();
    private final Map<String, HotfPerk> ranks = new LinkedHashMap<>();
    private final HotfIcons icons = new HotfIcons();
    /** Counts every {@link #calculate}. The panel is kept while this and what else it shows are the same. */
    private int version;
    private PanelState shown;
    private Element shownPanel;

    private record PanelState(int version, long balance, long available, int count, List<String> names) {}

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        ability = context.own(values.publish(ABILITY));
        tokens = context.own(values.publish(TOKENS));
        spent = context.own(values.publish(SPENT));
        tier = context.own(values.publish(TIER));
        disabled = context.own(values.publish(DISABLED));
        whispers = context.own(values.publish(WHISPERS));
        spentWhispers = context.own(values.publish(SPENT_WHISPERS));
        toMaxWhispers = context.own(values.publish(TO_MAX_WHISPERS));
        cheapest = context.own(values.publish(CHEAPEST));
        cheapestCost = context.own(values.publish(CHEAPEST_COST));
        affordable = context.own(values.publish(AFFORDABLE));
        refund = context.own(values.publish(REFUND));
        costMismatch = context.own(values.publish(COST_MISMATCH));
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        perks = context.own(values.publish(PERKS));
        notified = KEPT.open(context);
        detach();
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> attachProfile());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (identified || id.isEmpty()) {
                detach();
            }
            id.ifPresent(key -> attachProfile());
        }));
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> {
            detach();
            KEPT.forget(values);
            notified = KEPT.of(values);
        }));
        context.on(MenuChanged.class, event -> event.menu().filter(m -> TYPE.equals(m.type())).ifPresent(this::read));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), RESET, match -> {
            notified[0] = null;
            clear();
            pendingReset = !identified;
            publish();
            triggers.fire(Id.of("foraging.hotf_reset"), Map.of());
        }));
        context.own(context.service(SlotOverlays.class).addIcons(context.featureId(), (name, lore, menu) ->
                TYPE.equals(menu.type()) ? decorate(name, lore, settings.get(DISABLED_HIGHLIGHT)) : Optional.empty()));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                contents.menu().filter(m -> TYPE.equals(m.type()) && settings.get(PANEL))
                        .map(this::panel).orElse(Element.EMPTY)));
        context.own(context.service(Hud.class).add(HudWidget.builder("foraging.hotf").hiddenByDefault().name(HEART)
                .placement(Placement.below(Id.of("foraging.wood_rate"), 4)).show(Show.WHEN_ACTIVE)
                .activity(WHISPERS, AFFORDABLE)
                .happening(r -> settings.get(HUD) && r.get(AFFORDABLE).orElse(0L) > 0
                        && r.get(SkyblockValues.ISLAND).filter(i -> i.equals("galatea") || i.equals("foraging_2")).isPresent())
                .content(r -> settings.get(HUD) ? content(r) : Element.EMPTY)
                .preview(WHISPERS, 48210L).preview(CHEAPEST, "Sweep 13").preview(CHEAPEST_COST, 2744L)
                .preview(AFFORDABLE, 2L).build()));
        watch(context);
    }

    private void watch(FeatureContext context) {
        context.service(SkyblockState.class).tabList().widget(HotfCosts.WHISPERS).ifPresent(this::tab);
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equalsIgnoreCase(HotfCosts.WHISPERS)) event.widget().ifPresent(this::tab);
        });
    }

    private void tab(TabWidget widget) {
        find(widget.lines(), TAB).or(() -> find(List.of(widget.header()), TAB)).ifPresent(n -> {
            try {
                String next = expand(n);
                // The tab list rounds down ("17.5k"), so keep an exact balance from the menu.
                if (rounded(n, Long.parseLong(next))) return;
                updateBalance(next);
            } catch (ArithmeticException | NumberFormatException invalid) {
                return;
            }
            if (identified) {
                tracker.setLabel("balance", fields.get("balance"));
                tracker.setLabel("time", fields.get("time"));
            }
            publishBalance();
            checkUpgrade();
        });
    }

    private boolean rounded(String n, long next) {
        if (Character.isDigit(n.charAt(n.length() - 1)) || balance <= next) return false;
        int dot = n.indexOf('.');
        long step = Long.parseLong(expand("1" + n.charAt(n.length() - 1)));
        for (int digits = dot < 0 ? 0 : n.length() - dot - 2; digits > 0; digits--) step /= 10;
        return balance - next < step;
    }

    private static String expand(String n) {
        int scale = switch (Character.toLowerCase(n.charAt(n.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            case 'b' -> 9;
            default -> 0;
        };
        String digits = scale == 0 ? n : n.substring(0, n.length() - 1);
        return Long.toString(new java.math.BigDecimal(digits.replace(",", "")).movePointRight(scale).longValueExact());
    }

    private void updateBalance(String n) {
        long next = Long.parseLong(n.replace(",", ""));
        if (next < balance) notified[0] = null;
        balance = next;
        fields.put("balance", Long.toString(next));
        fields.put("time", Long.toString(clock.millis()));
    }

    private void detach() {
        identified = false;
        pendingReset = false;
        clear();
        publish();
    }

    private void clear() {
        fields.clear();
        ranks.clear();
        learning.clear();
        balance = -1;
    }

    // A menu (or reset) can arrive before the UUID. Only fill gaps from this profile's saved labels.
    private void attachProfile() {
        identified = true;
        notified = KEPT.of(values);
        if (!pendingReset) {
            for (String key : LABELS) {
                tracker.label(key).filter(s -> !s.isEmpty()).ifPresent(s -> fields.putIfAbsent(key, s));
            }
            // A previously selected ability may already have appeared as unselected on this page.
            HotfPerk current = ranks.get(fields.get("ability"));
            if (current != null && (current.state() == HotfPerk.State.DISABLED || current.state() == HotfPerk.State.LOCKED)) {
                fields.remove("ability");
            }
            tracker.label("learning").orElse("").lines().forEach(line -> {
                int split = line.lastIndexOf(": ");
                if (split > 0) {
                    String key = line.substring(0, split);
                    HotfLearn saved = HotfLearn.restore(line.substring(split + 2));
                    var live = learning.getOrDefault(key, HotfLearn.EMPTY);
                    if (live.mismatch() || live.confidence().equals("learned")) return;
                    learning.put(key, ranks.containsKey(key) ? saved.observe(ranks.get(key)) : saved);
                }
            });
            tracker.label("perks").orElse("").lines().forEach(line -> {
                int split = line.lastIndexOf(": ");
                if (split > 0) {
                    String name = line.substring(0, split);
                    ranks.putIfAbsent(HotfCosts.key(name), HotfPerk.restore(name, line.substring(split + 2)));
                }
            });
        }
        pendingReset = false;
        publish();
        if (balance >= 0) checkUpgrade();
    }

    /** One perk as published and as saved, kept while the perk is equal. */
    private record Line(HotfPerk perk, String text, String saved) {}

    private final Map<String, Line> lines = new HashMap<>();

    private void publish() {
        lines.keySet().retainAll(ranks.keySet());
        var published = new StringJoiner("\n");
        var saved = new StringJoiner("\n");
        for (var rank : ranks.entrySet()) {
            HotfPerk perk = rank.getValue();
            Line line = lines.get(rank.getKey());
            if (line == null || !line.perk.equals(perk)) {
                line = new Line(perk, perk.name() + ": " + perk.summary(), perk.name() + ": " + perk.saved());
                lines.put(rank.getKey(), line);
            }
            published.add(line.text);
            saved.add(line.saved);
        }
        String text = published.toString();
        if (identified) {
            for (String key : LABELS) {
                tracker.setLabel(key, fields.getOrDefault(key, ""));
            }
            tracker.setLabel("learning", learning.entrySet().stream()
                    .map(e -> e.getKey() + ": " + e.getValue().saved()).collect(Collectors.joining("\n")));
            tracker.setLabel("perks", saved.toString());
        }
        Optional.ofNullable(fields.get("ability")).ifPresentOrElse(ability::set, ability::clear);
        number("tokens", tokens);
        number("spent", spent);
        number("tier", tier);
        calculate();
        if (text.isEmpty()) {
            perks.clear();
            disabled.clear();
        } else {
            perks.set(text);
            disabled.set(ranks.values().stream().filter(s -> s.state() == HotfPerk.State.DISABLED).count());
        }
    }

    private void number(String key, ValuePublisher<Long> target) {
        Optional.ofNullable(fields.get(key)).filter(s -> s.matches("\\d{1,3}")).map(Long::valueOf)
                .ifPresentOrElse(target::set, target::clear);
    }

    private static Optional<String> find(List<String> lore, TextPattern pattern) {
        for (String raw : lore) {
            var match = pattern.compiled().matcher(raw.strip());
            if (match.matches()) {
                return Optional.of(match.group("n"));
            }
        }
        return Optional.empty();
    }

    private void read(Menu menu) {
        String before = fields.get("ability");
        String balanceBefore = fields.get("balance");
        boolean hasRefund = false;
        boolean changedRank = false;
        boolean news = false;
        for (MenuItem item : menu.items()) {
            if (!ForagingPatterns.RESET.compiled().matcher(item.name().strip()).matches()) continue;
            for (String line : item.lore()) {
                var match = REFUND_LINE.compiled().matcher(line.strip());
                if (match.matches()) {
                    String key = match.group("currency").equals(HotfCosts.WHISPERS) ? "refund" : "spent";
                    if (key.equals("refund")) hasRefund = true;
                    String n = match.group("n").replace(",", "");
                    news |= !n.equals(fields.put(key, n));
                }
            }
        }
        for (MenuItem item : menu.items()) {
            String name = item.name().strip();
            var icon = icons.get(name, item.lore());
            if (icon.kind() == HotfIcons.Kind.HEART) {
                news |= heart("tokens", find(item.lore(), AVAILABLE));
                news |= heart("spent", find(item.lore(), USED));
                find(item.lore(), BALANCE).ifPresent(this::updateBalance);
                news |= heart("tier", find(item.lore(), RANK));
            } else if (icon.kind() == HotfIcons.Kind.PERK) {
                HotfPerk perk = icon.perk();
                if (perk.cost() != null || perk.level() >= 0 || perk.state() != HotfPerk.State.UNKNOWN
                        || HotfCosts.RULES.containsKey(HotfCosts.key(name))) {
                    String key = HotfCosts.key(name);
                    var previous = ranks.put(key, perk);
                    if (previous != null && previous.level() != perk.level()) changedRank = true;
                    var learned = learning.getOrDefault(key, HotfLearn.EMPTY).observe(perk);
                    news |= !perk.equals(previous) | !learned.equals(learning.put(key, learned));
                }
                if (perk.selected()) {
                    news |= !name.equals(fields.put("ability", name));
                } else if (perk.state() == HotfPerk.State.DISABLED || perk.state() == HotfPerk.State.LOCKED) {
                    news |= fields.remove("ability", name);
                }
            }
        }
        if (changedRank && !hasRefund) fields.remove("refund");
        // The server repaints the whole tree for one icon. Everything else was published with its last change.
        if (news || !Objects.equals(balanceBefore, fields.get("balance"))) publish();
        else if (identified) tracker.setLabel("time", fields.getOrDefault("time", ""));
        checkUpgrade();
        String after = fields.get("ability");
        if (after != null && !after.equals(before)) {
            triggers.fire(Id.of("foraging.hotf_ability_changed"), Map.of("ability", after));
        }
    }

    /** Keeps a number of the heart. Whether it is a new one. */
    private boolean heart(String key, Optional<String> n) {
        return n.isPresent() && !n.get().equals(fields.put(key, n.get()));
    }

    private Optional<SlotDecoration> decorate(String name, List<String> lore, boolean highlight) {
        var icon = icons.get(name, lore);
        if (icon.kind() == HotfIcons.Kind.HEART) {
            return find(lore, AVAILABLE).map(n -> SlotDecoration.text(n, 0x55FFFF));
        }
        if (icon.kind() != HotfIcons.Kind.PERK) {
            return Optional.empty();
        }
        HotfPerk perk = icon.perk();
        if (perk.state() == HotfPerk.State.LOCKED) return Optional.empty();
        Optional<String> text = perk.level() > 0 && !perk.maxed()
                ? Optional.of(Integer.toString(perk.level())) : Optional.empty();
        OptionalInt tint = OptionalInt.empty();
        if (highlight && perk.state() == HotfPerk.State.DISABLED) {
            text = Optional.of("off");
            tint = OptionalInt.of(0x66FF5555);
        } else if (perk.maxed()) {
            tint = OptionalInt.of(0x6655FF55);
        }
        return text.isEmpty() && tint.isEmpty() ? Optional.empty()
                : Optional.of(new SlotDecoration(text, 0xFFFF55, tint));
    }

    /** A plan follows from its perk and what was learned of its price, so one stays while both are equal. */
    private record Planned(HotfPerk perk, HotfLearn learned, Plan plan) {}

    private final Map<String, Planned> planned = new HashMap<>();

    private void calculate() {
        planned.keySet().retainAll(ranks.keySet());
        version++;
        plans.clear();
        List<String> warnings = new ArrayList<>();
        ranks.forEach((key, perk) -> {
            if (perk.toggle() && perk.cost() == null && !HotfCosts.RULES.containsKey(key)) return;
            HotfLearn learned = learning.getOrDefault(key, HotfLearn.EMPTY);
            Planned known = planned.get(key);
            if (known == null || !known.perk.equals(perk) || !known.learned.equals(learned)) {
                known = new Planned(perk, learned, HotfCosts.plan(perk, learned.exponent()));
                planned.put(key, known);
            }
            Plan plan = known.plan;
            plans.put(key, plan);
            if (!plan.mismatch().isEmpty()) warnings.add(plan.mismatch());
            if (learned.mismatch()) warnings.add(key + " price changed at target " + learned.target());
        });
        costMismatch.set(warnings.isEmpty() ? "?" : String.join("\n", warnings));
        var paid = HotfCosts.total(plans, false);
        paid.ifPresentOrElse(spentWhispers::set, spentWhispers::clear);
        HotfCosts.total(plans, true).ifPresentOrElse(toMaxWhispers::set, toMaxWhispers::clear);
        var observed = Optional.ofNullable(fields.get("refund")).filter(n -> n.matches("\\d{1,12}")).map(Long::valueOf);
        String preview = "Whispers " + observed.or(() -> paid).map(Hotf::format).orElse("?")
                + ", Tokens " + fields.getOrDefault("spent", "?");
        refund.set(preview);
        ranked = HotfCosts.cheapest(plans.values());
        if (ranked.isEmpty()) {
            cheapest.clear();
            cheapestCost.clear();
        } else {
            Plan best = ranked.getFirst();
            cheapest.set(best.name());
            cheapestCost.set(best.next().orElseThrow().amount());
        }
        publishBalance();
    }

    private void publishBalance() {
        if (balance < 0) {
            whispers.clear();
            affordable.clear();
        } else {
            whispers.set(balance);
            affordable.set(ranked.stream().filter(p -> p.next().orElseThrow().amount() <= balance).count());
        }
    }

    private void checkUpgrade() {
        if (ranked.isEmpty()) {
            if (identified) notified[0] = null;
            return;
        }
        Plan best = ranked.getFirst();
        if (best.name().equals(notified[0])) return;
        notified[0] = null;
        long cost = best.next().orElseThrow().amount();
        if (balance < cost) return;
        notified[0] = best.name();
        triggers.fire(Id.of("foraging.hotf_upgrade_affordable"),
                Map.of("perk", best.name(), "cost", cost, "whispers", balance));
        if (settings.get(AFFORD_ALERT)) {
            alerts.chat("You can afford " + best.name() + " in the Heart of the Forest");
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private static Tone tone(Plan plan, long balance, HotfLearn learned) {
        if (!plan.mismatch().isEmpty() || learned.mismatch()) {
            return Tone.WARNING;
        }
        return plan.next().filter(c -> c.currency().equals(HotfCosts.WHISPERS) && c.amount() <= balance)
                .isPresent() ? Tone.SUCCESS : Tone.NEUTRAL;
    }

    private static String format(long amount) {
        return String.format(Locale.ROOT, "%,d", amount);
    }

    private static String compact(long n) {
        return ShortNumber.of(n);
    }

    private Element panel(Menu menu) {
        long available = Optional.ofNullable(fields.get("tokens")).filter(n -> n.matches("\\d{1,3}"))
                .map(Long::parseLong).orElse(-1L);
        int count = settings.get(LEVELS).intValue();
        var names = new ArrayList<String>(menu.items().size());
        for (var item : menu.items()) names.add(item.name());
        var state = new PanelState(version, balance, available, count, names);
        if (!state.equals(shown)) {
            shownPanel = panel(menu, plans, learning, balance, available, count, perkRows);
            shown = state;
        }
        return shownPanel;
    }

    private final PerkRows perkRows = new PerkRows();

    /**
     * The row of each perk, kept while its plan and what was learned of its price are the same. They also follow the
     * balance, the tokens and the setting: when one changes, all rows are made again.
     */
    private static final class PerkRows {
        /** More than the tree has perks. */
        private static final int LIMIT = 256;

        private record Known(Plan plan, HotfLearn learned, Element row) {}

        private final Map<String, Known> perks = new HashMap<>();
        private long balance;
        private long available;
        private int count;

        private void basis(long balance, long available, int count) {
            if (balance == this.balance && available == this.available && count == this.count) return;
            perks.clear();
            this.balance = balance;
            this.available = available;
            this.count = count;
        }

        Element perk(Plan plan, HotfLearn learned) {
            Known known = perks.get(plan.name());
            if (known != null && known.plan == plan && known.learned.equals(learned)) return known.row;
            if (perks.size() >= LIMIT) perks.clear();
            Element row = row(plan, learned);
            perks.put(plan.name(), new Known(plan, learned, row));
            return row;
        }

        /** What the next level costs, green when you can buy it, and quietly what the levels after it add up to. */
        private Element row(Plan plan, HotfLearn learned) {
            boolean rough = learned.confidence().equals("learned_once") || plan.name().equals("Daily Wishes");
            var next = plan.next();
            String cost = next.map(c -> c.currency().equals(HotfCosts.TOKEN)
                    ? c.amount() + (c.amount() == 1 ? " token" : " tokens") : (rough ? "~" : "") + compact(c.amount()))
                    .orElse("cost not read");
            boolean unlock = next.filter(c -> c.currency().equals(HotfCosts.TOKEN) && c.amount() <= available).isPresent();
            Span price = new Span(cost, (unlock ? Tone.SUCCESS : tone(plan, balance, learned)).text(), true);
            int levels = Math.min(count, plan.remaining().size());
            var ahead = plan.nextN(levels);
            if (levels < 2 || ahead.isEmpty()) return Ui.row(plan.name(), price);
            return Ui.row(plan.name(), price, Span.of(" · ×" + levels + " " + compact(ahead.orElseThrow()),
                    ThemeTokens.HUD_LABEL));
        }
    }

    /** The perks of this page you can still raise, cheapest first, and the cheapest of the other pages if it beats them. */
    static Element panel(Menu menu, Map<String, Plan> plans, Map<String, HotfLearn> learning,
                         long balance, long available, int count) {
        return panel(menu, plans, learning, balance, available, count, new PerkRows());
    }

    private static Element panel(Menu menu, Map<String, Plan> plans, Map<String, HotfLearn> learning,
                                 long balance, long available, int count, PerkRows perkRows) {
        perkRows.basis(balance, available, count);
        var here = new ArrayList<Plan>();
        for (MenuItem item : menu.items()) {
            Plan plan = plans.get(HotfCosts.key(item.name()));
            if (plan != null && !plan.remaining().isEmpty() && !here.contains(plan)) here.add(plan);
        }
        here.sort(Comparator.comparingLong(Hotf::order));
        List<Element> rows = new ArrayList<>();
        HotfCosts.cheapest(plans.values()).stream().findFirst()
                .filter(best -> !here.contains(best) && here.stream().noneMatch(p -> order(p) <= order(best)))
                .ifPresent(best -> rows.add(Ui.row("Cheapest: " + best.name(),
                        new Span(compact(best.next().orElseThrow().amount()),
                                tone(best, balance, learning.getOrDefault(best.name(), HotfLearn.EMPTY)).text(), true))));
        here.stream().limit(PANEL_ROWS)
                .forEach(plan -> rows.add(perkRows.perk(plan, learning.getOrDefault(plan.name(), HotfLearn.EMPTY))));
        if (here.size() > PANEL_ROWS) rows.add(Ui.hint("+" + (here.size() - PANEL_ROWS) + " more"));
        return rows.isEmpty() ? Element.EMPTY
                : Ui.card(Ui.header(HEART, balance < 0 ? Element.EMPTY : Ui.value(compact(balance) + " Whispers"
                        + (available <= 0 ? "" : " · " + available + (available == 1 ? " token" : " tokens")))), rows);
    }

    private static final int PANEL_ROWS = 8;

    /** Unlocks with a token first, then by price; an unknown price last. */
    private static long order(Plan plan) {
        return plan.next().map(c -> c.currency().equals(HotfCosts.TOKEN) ? 0 : c.amount()).orElse(Long.MAX_VALUE);
    }

    static Element content(ValueReader reader) {
        List<Element> rows = new ArrayList<>();
        long have = reader.get(WHISPERS).orElse(-1L);
        long cost = reader.get(CHEAPEST_COST).orElse(-1L);
        rows.add(Ui.row("Whispers", have < 0 ? "unknown" : compact(have), Tone.NEUTRAL));
        if (cost > 0) {
            rows.add(Ui.row("Next perk", reader.get(CHEAPEST).orElse("Perk") + " for " + compact(cost),
                    have >= cost ? Tone.SUCCESS : Tone.NEUTRAL));
            if (have >= 0 && have < cost) rows.add(Ui.meter((float) have / cost));
        } else if (reader.get(PERKS).isEmpty()) {
            rows.add(Ui.hint("Open /hotf once to read your perks"));
        }
        // No title: a closed card shows two lines, and Whispers and the next perk are the two.
        return Ui.card(Element.EMPTY, rows);
    }
}
