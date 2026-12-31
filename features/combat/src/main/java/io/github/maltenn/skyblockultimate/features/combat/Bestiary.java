package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "combat.bestiary")
public final class Bestiary implements Feature {
    private static final String PREFIX = "combat.bestiary.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 10).onlyIf(PANEL);
    public static final Setting<String> SORT = Setting.choice(PREFIX + "sort", "next", "next", "max", "share", "time").onlyIf(PANEL);
    public static final Setting<Boolean> HIDE_LOCKED = Setting.toggle(PREFIX + "hide_locked", true).onlyIf(PANEL);
    public static final Setting<Long> NEAR = Setting.wholeNumber(PREFIX + "near", 0, 0, 1000).more();
    public static final Setting<Boolean> TIER_LINE = Setting.toggle(PREFIX + "tier_line", false).more();
    public static final Setting<Boolean> BUTTON = Setting.toggle(PREFIX + "highlight_button", true);
    public static final Setting<Boolean> MARKS = Setting.toggle(PREFIX + "highlight_marks", true).more();
    private static final Setting<Boolean> GHOSTS = Setting.toggle("combat.ghosts.enabled", true);

    public static final ValueKey<String> FAMILY = ValueKey.of("bestiary.family", String.class);
    public static final ValueKey<Long> TIER = ValueKey.of("bestiary.tier", Long.class);
    public static final ValueKey<Long> KILLS = ValueKey.of("bestiary.kills", Long.class);
    public static final ValueKey<Long> TO_NEXT = ValueKey.of("bestiary.to_next", Long.class);
    public static final ValueKey<Long> TO_MAX = ValueKey.of("bestiary.to_max", Long.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("bestiary.percent", Double.class);
    public static final ValueKey<Double> PER_HOUR = ValueKey.of("bestiary.per_hour", Double.class);
    public static final ValueKey<Double> MINUTES_TO_NEXT = ValueKey.of("bestiary.minutes_to_next", Double.class);
    public static final ValueKey<Long> MILESTONE = ValueKey.of("bestiary.milestone", Long.class);
    public static final ValueKey<String> CLOSEST = ValueKey.of("bestiary.closest", String.class);
    public static final ValueKey<Long> CLOSEST_LEFT = ValueKey.of("bestiary.closest_left", Long.class);
    public static final ValueKey<Long> KNOWN_FAMILIES = ValueKey.of("bestiary.known_families", Long.class);
    public static final ValueKey<Long> COMPLETE_FAMILIES = ValueKey.of("bestiary.complete_families", Long.class);

    private static final Optional<SlotDecoration> MARK = Optional.of(SlotDecoration.corner("✓", TooltipLine.GREEN));

    private final Map<String, Family> session = new HashMap<>();
    private final Set<String> tiers = new HashSet<>();
    private final Set<String> near = new HashSet<>();
    private final TitleMatch title = new TitleMatch(BestiaryPatterns.TITLE);
    private final TitleMatch search = new TitleMatch(BestiaryPatterns.SEARCH);
    private final BestiaryPage.Reader reader = new BestiaryPage.Reader();
    private BestiaryMemory memory;
    private PaceBook pace;
    private Settings settings;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Runnable publish;
    private Subscription timer;
    private List<String> lastLines;
    private boolean identified;
    private boolean widgetSeen;
    private Menu menu;
    private BestiaryPage page;
    private Element panel;
    private BestiaryPlan plan;
    private long panelSecond;
    private boolean profileDirty;
    private boolean panelHasPace;
    private long maxUntil;
    private String maxKey;
    private BestiaryPicks picks;
    private MenuButtons buttons;
    private SlotOverlays overlays;
    private Subscription marks;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        memory = new BestiaryMemory(context.service(Trackers.class).tracker(Id.of("bestiary")));
        Values values = context.service(Values.class);
        picks = new BestiaryPicks(settings, values);
        buttons = context.service(MenuButtons.class);
        overlays = context.service(SlotOverlays.class);
        publish = publishers(context, values);
        resetSession();
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            reset();
            // Tab list and menu came before the id and do not repeat themselves.
            if (id.isPresent() && !identified) {
                var state = context.service(SkyblockState.class);
                state.tabList().widget("Bestiary").ifPresent(w -> tab(w.lines()));
                state.menu().ifPresent(this::menu);
            }
            identified = id.isPresent();
        }));
        context.own(values.observe(Ghosts.IN_MIST, ignored -> publish.run()));
        for (var setting : List.of(HUD, PANEL, ROWS, SORT, HIDE_LOCKED, NEAR, TIER_LINE, GHOSTS)) {
            context.own(settings.onChange(setting, ignored -> {
                if (page != null && setting == PANEL) plan = plan();
                refresh();
            }));
        }
        context.own(settings.onChange(MobHighlight.NAMES, ignored -> picked(context)));
        context.own(settings.onChange(MARKS, ignored -> picked(context)));
        context.own(settings.onChange(BUTTON, ignored -> buttons.invalidate()));
        context.own(buttons.add(context.featureId(), this::button));
        context.own((Subscription) () -> {
            if (marks != null) marks.close();
        });
        context.own(context.service(ModCommands.class).add(context.featureId(), "bestiary", new ModCommands.Command() {
            @Override
            public String run(String input) {
                return input.equalsIgnoreCase("next") ? next() : picks.run(input, memory.all(), page);
            }

            @Override
            public List<String> suggest(String typed) {
                return picks.suggest(memory.all());
            }
        }));
        picked(context);
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.bestiary").hiddenByDefault().name("Bestiary")
                .placement(Placement.below(Id.of("combat.stacks"), 4)).show(Show.WHEN_ACTIVE)
                .activity(BestiaryCard.CARD).happening(v -> v.get(BestiaryCard.CARD).isPresent())
                .content(v -> v.get(BestiaryCard.CARD).map(BestiaryCard::render).orElse(Element.EMPTY))
                .preview(BestiaryCard.CARD, BestiaryCard.PREVIEW).build()));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                contents.menu().orElse(null) == menu ? panel() : Element.EMPTY));
        context.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Bestiary")) tab(event.widget().map(w -> w.lines()).orElse(null));
        });
        context.service(SkyblockState.class).tabList().widget("Bestiary").ifPresent(w -> tab(w.lines()));
    }

    private void reset() {
        memory.reload();
        resetSession();
    }

    private void resetSession() {
        pace = new PaceBook();
        widgetSeen = false;
        lastLines = null;
        menu = null;
        page = null;
        maxKey = null;
        session.clear();
        tiers.clear();
        near.clear();
        refresh();
    }

    private void menu(Menu current) {
        if (menu == current) return;
        menu = current;
        long now = clock.millis();
        page = current == null || !bestiary(current.title().strip()) ? null : reader.read(current, now).orElse(null);
        panel = Element.EMPTY;
        if (page == null) return;
        page.milestone().ifPresent(memory::milestone);
        page.tiers().ifPresent(memory::tiers);
        var currentFamilies = new java.util.ArrayList<Family>();
        for (Family family : page.families()) {
            Family merged = memory.merge(family, true);
            currentFamilies.add(merged);
            if (merged.readAt() == now) changed(merged, false, now);
        }
        page = new BestiaryPage(page.kind(), List.copyOf(currentFamilies), page.areas(), page.milestone(), page.tiers(),
                page.progressHidden(), page.variants(), page.slots());
        picks.learn(page);
        if (page.kind() == BestiaryPage.Kind.VARIANTS) buttons.invalidate();
        plan = settings.get(PANEL) ? plan() : null;
        refresh();
    }

    private BestiaryPlan plan() {
        var milestone = memory.milestone();
        return milestone.isEmpty() ? null : BestiaryPlan.of(milestone.getAsInt(), memory.tiers(), memory::get);
    }

    private String next() {
        if (memory.milestone().isEmpty()) return "Open /bestiary once, so that your milestone is known";
        var next = plan();
        return next == null ? "No more milestones with a reward" : next.text();
    }

    private boolean bestiary(String shown) {
        return title.test(shown) || search.test(shown);
    }

    /** The names to highlight changed, here or through {@code /sbu highlight}. */
    private void picked(FeatureContext context) {
        picks.reload();
        if (marks != null) marks.close();
        // Registering again drops the cached marks, so a click shows at once.
        marks = picks.isEmpty() || !settings.get(MARKS) ? null
                : overlays.addMenuSlots(context.featureId(), (item, shown) -> page != null && shown.equals(menu)
                        && picks.has(page.slots().get(item.slot())) ? MARK : Optional.empty());
        buttons.invalidate();
        preparePanel(clock.millis());
    }

    /** One mob's own page, where a click can only mean that mob. The command runs here and is never sent. */
    private List<MenuButton> button(Optional<Menu> shown) {
        if (page == null || page.kind() != BestiaryPage.Kind.VARIANTS || page.families().isEmpty()
                || !settings.get(BUTTON) || !shown.equals(Optional.ofNullable(menu))) return List.of();
        Family family = page.families().getFirst();
        if (!HighlightNames.safe(family.name())) return List.of();
        return List.of(new MenuButton("bestiary_highlight", picks.has(family.key()) ? "Stop highlighting" : "Highlight mob",
                "minecraft:spyglass", "sbu bestiary " + family.name(), MenuButtons.State.NORMAL, false));
    }

    private void tab(List<String> lines) {
        if (lines == null) {
            lastLines = null;
            pace.missing();
        } else {
            if (lines.equals(lastLines)) return;
            widgetSeen = true;
            lastLines = List.copyOf(lines);
            long now = clock.millis();
            for (var line : BestiaryTab.read(lines)) {
                Family f = memory.tab(line, now);
                if (f.readAt() != now || f.tier().orElse(-1) != line.tier()
                        || line.kills() >= 0 && f.kills() != line.kills()) continue;
                if (line.kills() >= 0) pace.read(f.key(), f.kills(), now);
                changed(f, true, now);
            }
        }
        refresh();
    }

    private void changed(Family f, boolean tab, long now) {
        Family old = session.put(f.key(), f);
        if (old == null) return;
        if (f.complete() && !old.complete()) {
            maxKey = f.key();
            maxUntil = now + 10_000;
        }
        int tier = f.tier().orElse(-1);
        if (old.tier().isPresent() && tier > old.tier().getAsInt() && tiers.add(f.key() + ":" + tier)) {
            triggers.fire(Id.of("bestiary.tier_up"), Map.of("family", f.name(), "from", (long) old.tier().getAsInt(),
                    "to", (long) tier, "kills", f.kills(), "complete", f.complete()));
            if (tab && settings.get(TIER_LINE)) alerts.asked(f.name() + " reached tier " + tier, 3);
        }
        long threshold = settings.get(NEAR);
        long left = f.toNext();
        if (threshold > 0 && left > 0 && left <= threshold && old.toNext() > threshold
                && old.tier().equals(f.tier()) && pace.focus(now).orElse("").equals(f.key())
                && near.add(f.key() + ":" + tier)) {
            alerts.line(f.name() + " · " + (f.exact() ? "" : "~") + left + " kills to tier " + (tier + 1), 3);
            triggers.fire(Id.of("bestiary.near"), Map.of("family", f.name(), "left", left, "tier", tier + 1L));
        }
    }

    private void refresh() {
        profileDirty = true;
        publish.run();
        preparePanel(clock.millis());
    }

    private Element panel() {
        if (page == null || !settings.get(PANEL)) return Element.EMPTY;
        long now = clock.millis();
        if (panelHasPace && panelSecond != now / 1000) preparePanel(now);
        return panel;
    }

    private void preparePanel(long now) {
        if (page == null || !settings.get(PANEL)) return;
        var rates = new HashMap<String, Double>();
        for (var f : memory.all()) pace.perHour(f.key(), now).ifPresent(r -> rates.put(f.key(), r));
        var ranked = BestiaryRank.first(settings.get(ROWS).intValue(), memory.all(), settings.get(SORT), rates,
                settings.get(HIDE_LOCKED));
        panel = new BestiaryPanel(page, plan, ranked, Map.copyOf(rates),
                memory.milestone(), memory.all().isEmpty(), widgetSeen, now, picks.names()).render();
        panelSecond = now / 1000;
        panelHasPace = !rates.isEmpty() || pace.focus(now).isPresent();
    }

    private Runnable publishers(FeatureContext context, Values values) {
        var family = context.own(values.publish(FAMILY));
        var tier = context.own(values.publish(TIER));
        var kills = context.own(values.publish(KILLS));
        var toNext = context.own(values.publish(TO_NEXT));
        var toMax = context.own(values.publish(TO_MAX));
        var percent = context.own(values.publish(PERCENT));
        var perHour = context.own(values.publish(PER_HOUR));
        var minutesToNext = context.own(values.publish(MINUTES_TO_NEXT));
        var milestone = context.own(values.publish(MILESTONE));
        var closest = context.own(values.publish(CLOSEST));
        var closestLeft = context.own(values.publish(CLOSEST_LEFT));
        var knownFamilies = context.own(values.publish(KNOWN_FAMILIES));
        var completeFamilies = context.own(values.publish(COMPLETE_FAMILIES));
        var card = context.own(values.publish(BestiaryCard.CARD));
        return () -> {
            if (profileDirty) {
                profileDirty = false;
                knownFamilies.set((long) memory.all().size());
                long complete = 0;
                for (Family known : memory.all()) if (known.complete()) complete++;
                completeFamilies.set(complete);
                memory.milestone().ifPresentOrElse(n -> milestone.set((long) n), milestone::clear);
                Family next = BestiaryRank.closest(memory.all());
                if (next != null) {
                    closest.set(next.name());
                    closestLeft.set(next.toNext());
                } else {
                    closest.clear();
                    closestLeft.clear();
                }
            }
            long now = clock.millis();
            Family f = pace.focus(now).map(memory::get).orElse(null);
            if (f == null) {
                if (timer != null) timer.close();
                timer = null;
                family.clear();
                tier.clear();
                kills.clear();
                toNext.clear();
                toMax.clear();
                percent.clear();
                perHour.clear();
                minutesToNext.clear();
                card.clear();
                return;
            }
            if (timer == null) timer = context.scheduler().every(20, () -> publish.run());
            family.set(f.name());
            f.tier().ifPresentOrElse(n -> tier.set((long) n), tier::clear);
            if (f.kills() >= 0) kills.set(f.kills());
            else kills.clear();
            f.leftToNext().ifPresentOrElse(toNext::set, toNext::clear);
            f.leftToMax().ifPresentOrElse(toMax::set, toMax::clear);
            f.nextShare().ifPresentOrElse(v -> percent.set(100 * v), percent::clear);
            var rate = pace.perHour(f.key(), now);
            rate.ifPresentOrElse(perHour::set, perHour::clear);
            if (rate.isPresent() && f.leftToNext().isPresent()) {
                minutesToNext.set(f.leftToNext().getAsLong() * 60d / rate.getAsDouble());
            } else minutesToNext.clear();
            boolean ghost = f.key().equals("ghost") && settings.get(GHOSTS) && values.get(Ghosts.IN_MIST).orElse(false);
            if (settings.get(HUD) && !ghost && (!f.complete() || f.key().equals(maxKey) && now < maxUntil)) {
                card.set(new BestiaryCard(f, rate));
            } else card.clear();
        };
    }
}
