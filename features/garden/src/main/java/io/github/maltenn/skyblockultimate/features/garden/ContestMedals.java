package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.garden.ContestPaceCards.Card;
import java.time.*;
import java.util.*;
import java.util.function.*;

@RegisterFeature(id = "garden.contest_medals", islands = {"garden"})
public final class ContestMedals implements Feature {
    private static final String PREFIX = "garden.contest_medals.";
    public static final Setting<Boolean> SHOW = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    private static final Setting<Boolean> REWARDS = Setting.toggle("garden.contest_rewards.enabled", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "reached_line", true);
    public static final Setting<String> TARGET = Setting.choice(PREFIX + "target", "next",
            "next", "bronze", "silver", "gold", "platinum", "diamond");
    public static final Setting<Long> HISTORY = Setting.wholeNumber(PREFIX + "history", 10, 3, 20);

    public static final Setting<Boolean> FORTUNE = Setting.toggle(PREFIX + "fortune", true);

    public static final Setting<Boolean> RESULT = Setting.toggle(PREFIX + "result", true);
    private static final Kept<ContestEnd> KEPT = new Kept<>(ContestEnd::new);

    static final ValueKey<ContestPaceCards.Plan> PLAN = ValueKey.of("garden.contest_fortune_plan", ContestPaceCards.Plan.class);
    static final ValueKey<Card> CARD = ValueKey.of("garden.contest_now_card", Card.class);
    static final ValueKey<String> CROP = ValueKey.of("garden.contest_now_crop", String.class);
    static final ValueKey<Long> LEFT = ValueKey.of("garden.contest_now_seconds_left", Long.class);
    static final ValueKey<Long> COUNT = ValueKey.of("garden.contest_now_collected", Long.class);
    static final ValueKey<String> PLACEMENT = ValueKey.of("garden.contest_now_placement", String.class);
    static final ValueKey<Double> TOP = ValueKey.of("garden.contest_now_top_percent", Double.class);
    static final ValueKey<Long> PACE = ValueKey.of("garden.contest_now_pace", Long.class);
    static final ValueKey<Long> PROJECTED = ValueKey.of("garden.contest_now_projected", Long.class);
    static final ValueKey<String> BRACKET = ValueKey.of("garden.contest_now_projected_bracket", String.class);
    static final ValueKey<String> GOAL = ValueKey.of("garden.contest_now_target", String.class);
    static final ValueKey<Long> SCORE = ValueKey.of("garden.contest_now_target_score", Long.class);
    static final ValueKey<Long> GAP = ValueKey.of("garden.contest_now_to_target", Long.class);
    static final ValueKey<Long> NEED = ValueKey.of("garden.contest_now_need_per_min", Long.class);

    private FeatureContext ctx;
    private InstantSource clock;
    private Values values;
    private Settings settings;
    private Election election;
    private Tracker tracker;
    private ContestMedalBook book;
    private boolean identified;
    private ContestPaceState state;
    private final List<Consumer<Card>> outputs = new ArrayList<>();
    private boolean showing;
    private ContestPaceState.Live live;
    private Menu open;
    private Subscription panel;
    private ValuePublisher<ContestPaceCards.Plan> plan;

    @Override public void activate(FeatureContext context) {
        GardenReadings.CONTEST.join(context);
        ctx = context;
        clock = ctx.service(InstantSource.class);
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        election = ctx.service(Election.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        state = new ContestPaceState();
        identified = false;
        book = new ContestMedalBook();
        showing = false;
        outputs.clear();
        plan = ctx.own(values.publish(PLAN));
        publish(CROP, c -> c.live().crop());
        publish(LEFT, c -> c.live().seconds());
        publish(COUNT, c -> c.live().count());
        publish(PLACEMENT, Card::placement);
        publish(TOP, c -> c.live().top());
        publish(PACE, c -> c.live().pace());
        publish(PROJECTED, c -> c.live().pace() > 0 ? c.live().projected() : 0L);
        publish(BRACKET, c -> c.projected() == null || c.live().pace() == 0 ? "" : c.projected().title());
        publish(GOAL, c -> c.target() == null || c.goal() == 0 ? "" : c.target().title());
        publish(SCORE, Card::goal);
        publish(GAP, Card::gap);
        publish(NEED, Card::need);
        publish(CARD, c -> settings.get(SHOW) && !c.estimates().isEmpty() ? c : null);
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder("garden.contest_medals").hiddenByDefault()
                .name("hud.garden.contest_medals").placement(Placement.below(Id.of("garden.hud"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(c -> ContestPaceCards.hud(c, v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, ContestPaceCards.PREVIEW).build()));
        for (Setting<?> setting : List.of(SHOW, LINE, TARGET, HISTORY, PANEL, FORTUNE)) {
            settings.get(setting);
            ctx.own(settings.onChange(setting, ignored -> {
                refresh();
                updatePanel();
            }));
        }
        ctx.own(this::closePanel);
        ctx.own(settings.onChange(ContestRewards.PANEL, ignored -> updatePanel()));
        ctx.own(settings.onChange(REWARDS, ignored -> updatePanel()));
        ctx.on(ElectionUpdated.class, ignored -> {
            refresh();
            updatePanel();
        });
        settings.get(RESULT);
        KEPT.open(ctx);
        load();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        ctx.own(values.observe(SkyblockValues.SERVER, ignored -> {
            state = new ContestPaceState();
            clear();
        }));
        ctx.on(MenuChanged.class, e -> menu(e.menu()));
        ctx.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        var sky = ctx.service(SkyblockState.class);
        menu(sky.menu());
        sidebar(sky.sidebar());
        GardenTab.watch(ctx, "Jacob's Contest", widget -> {
            Instant now = clock.instant();
            if (!active(now)) return;
            state.tab(widget.map(TabWidget::lines).orElse(List.of()));
            update(now, false);
        });
        ctx.scheduler().every(20, () -> {
            refresh();
            result();
        });
    }

    private <T> void publish(ValueKey<T> key, Function<Card, T> read) {
        var publisher = ctx.own(values.publish(key));
        outputs.add(card -> {
            T next = card == null ? null : read.apply(card);
            if (Objects.equals(next, "") || next instanceof Number n && n.doubleValue() == 0) next = null;
            if (Objects.equals(values.get(key).orElse(null), next)) return;
            if (next == null) publisher.clear();
            else publisher.set(next);
        });
    }

    private void load() {
        var pending = identified ? null : book;
        if (identified) {
            closePanel();
            state = new ContestPaceState();
            clear();
        }
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        var labels = new HashMap<String, String>();
        if (identified) for (String crop : ContestPace.CROPS) {
            String label = ContestMedalBook.label(crop);
            tracker.label(label).ifPresent(value -> labels.put(label, value));
        }
        book = ContestMedalBook.decode(labels);
        if (pending != null && !pending.encode().isEmpty()) {
            book.merge(pending);
            save();
        }
        updatePanel();
    }

    private void save() {
        if (!identified) return;
        book.encode().forEach((key, data) -> {
            if (!tracker.label(key).filter(data::equals).isPresent()) tracker.setLabel(key, data);
        });
    }

    private void menu(Optional<Menu> menu) {
        if (menu.isEmpty() || menu.get().items().isEmpty() || ContestRead.page(menu.get().title()).isEmpty()) {
            closePanel();
            return;
        }
        if (menu.get().equals(open)) return;
        open = menu.get();
        boolean changed = false;
        for (MenuItem item : open.items()) changed |= book.read(item);
        if (changed) {
            save();
            refresh();
        }
        updatePanel();
    }

    private void closePanel() {
        open = null;
        plan.clear();
        if (panel != null) panel.close();
        panel = null;
    }

    private void updatePanel() {
        if (open == null) return;
        var goals = settings.get(FORTUNE) ? ContestPaceCards.goals(book, goated(), settings.get(HISTORY).intValue())
                : Map.<String, ContestPaceCards.Goals>of();
        if (goals.isEmpty()) plan.clear();
        else plan.set(new ContestPaceCards.Plan(goals));
        if (panel != null) panel.close();
        panel = null;
        // Respect the existing Your Contests panel switch while its owner is enabled.
        if (!settings.get(PANEL) || (settings.get(REWARDS) && !settings.get(ContestRewards.PANEL))) return;
        Element card = ContestPaceCards.panel(book, settings.get(TARGET), goated(), settings.get(HISTORY).intValue(),
                settings.get(FORTUNE));
        if (card != Element.EMPTY) {
            Menu current = open;
            panel = ctx.service(MenuPanels.class).add(ctx.featureId(),
                    contents -> contents.menu().filter(current::equals).isPresent() ? card : Element.EMPTY);
        }
    }

    /** One line for a contest that just ended: the menu shows the same only after claiming. */
    private void result() {
        long now = clock.instant().getEpochSecond();
        var end = KEPT.of(values);
        if (live != null) {
            end.note(live, now, values.get(BlocksPerSecond.BPS).orElse(0.0));
            return;
        }
        var done = end.over(now);
        if (done == null) return;
        ctx.service(Triggers.class).fire(Id.of("garden.contest_over"), Map.of("crop", done.crop(),
                "collected", done.count(), "bracket", done.bracket(), "blocks_per_second", done.speed()));
        if (!settings.get(RESULT)) return;
        ctx.service(Alerts.class).chat(done.crop() + " contest over: " + GardenHud.compact(done.count())
                + (done.bracket().isEmpty() ? "" : " · " + done.bracket())
                + String.format(Locale.ROOT, " · %.1f blocks/s", done.speed()));
    }

    private void sample(String crop, long rate, Instant now) {
        if (!book.savePace(crop, rate, fortune(crop), now)) return;
        save();
        updatePanel();
    }

    private long fortune(String crop) {
        var key = Fortune.CROPS.get(FortuneRead.canonical(crop));
        return key == null ? 0 : Math.round(values.get(key).orElse(0d));
    }

    private Optional<Boolean> goated() {
        return election.snapshot().map(s -> s.perks().stream().anyMatch(p -> p.name().equals("GOATed"))
                || s.minister().filter(m -> m.perk().name().equals("GOATed")).isPresent());
    }

    private boolean active(Instant now) {
        return state.active(now) && Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("garden");
    }

    private void sidebar(Sidebar sidebar) {
        Instant now = clock.instant();
        if (!active(now)) return;
        state.sidebar(sidebar, now);
        update(now, true);
    }

    private void clear() {
        live = null;
        if (showing) outputs.forEach(output -> output.accept(null));
        showing = false;
    }

    private void refresh() {
        Instant now = clock.instant();
        if (active(now)) update(now, false);
        else clear();
        long hourly = values.get(FarmingRate.PER_HOUR).orElse(0L);
        if (hourly > 0) sample(farming(), hourly / 60, now);
    }

    private String farming() {
        return ContestPace.crop(values.get(FarmingRate.CROP).orElse(""));
    }

    private void update(Instant now, boolean reading) {
        live = state.live(now, farming(), values.get(ContestWatch.CROPS).orElse(""),
                values.get(FarmingRate.PER_HOUR).orElse(0L)).orElse(null);
        if (live == null) {
            if (reading) state.crossings(Map.of());
            clear();
            return;
        }
        String crop = live.crop();
        var perk = goated();
        var estimates = book.estimates(crop, perk, settings.get(HISTORY).intValue());
        Card card = ContestPaceCards.card(live, estimates, book.goated(crop, perk), settings.get(TARGET), now);
        showing = true;
        outputs.forEach(output -> output.accept(card));
        if (!live.paused()) sample(crop, live.pace(), now);
        if (!reading) return;
        for (var crossing : state.crossings(estimates)) {
            if (settings.get(LINE)) ctx.service(Alerts.class).line(ContestPaceCards.reached(crossing, card), 3);
            ctx.service(Triggers.class).fire(Id.of("garden.contest_bracket_reached"), Map.of(
                    "crop", crop, "bracket", crossing.bracket().title(), "collected", live.count(),
                    "threshold", crossing.threshold(), "estimated", crossing.estimated()));
        }
    }
}
