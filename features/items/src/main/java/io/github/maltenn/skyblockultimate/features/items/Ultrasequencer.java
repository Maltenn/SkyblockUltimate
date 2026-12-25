package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

@RegisterFeature(id = "items.ultrasequencer")
public final class Ultrasequencer implements Feature {
    public static final Setting<Boolean> NUMBERS = Setting.toggle("items.ultrasequencer.numbers", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("items.ultrasequencer.panel", true);
    public static final Setting<Boolean> MARK_NEXT = Setting.toggle("items.ultrasequencer.mark_next", true);
    public static final Setting<Boolean> LOOK_AHEAD = Setting.toggle("items.ultrasequencer.look_ahead", true);
    public static final Setting<Boolean> FOLLOW = Setting.toggle("items.ultrasequencer.follow", true);
    public static final Setting<Boolean> GOAL_LINE = Setting.toggle("items.ultrasequencer.goal_line", false);

    public static final ValueKey<String> TIER = ValueKey.of("items.ultra_tier", String.class);
    public static final ValueKey<String> PHASE = ValueKey.of("items.ultra_phase", String.class);
    public static final ValueKey<Long> ROUND = ValueKey.of("items.ultra_round", Long.class);
    public static final ValueKey<Long> STEP = ValueKey.of("items.ultra_step", Long.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("items.ultra_next", Long.class);
    public static final ValueKey<Long> GOAL = ValueKey.of("items.ultra_goal", Long.class);
    public static final ValueKey<Long> BEST = ValueKey.of("items.ultra_best", Long.class);
    private ValuePublisher<String> tier;
    private ValuePublisher<String> phase;
    private ValuePublisher<Long> round;
    private ValuePublisher<Long> step;
    private ValuePublisher<Long> next;
    private ValuePublisher<Long> goal;
    private ValuePublisher<Long> best;
    private Id owner;
    private Settings settings;
    private ItemGuard guard;
    private MenuPanels panels;
    private SlotOverlays overlays;
    private Alerts alerts;
    private Tracker tracker;
    private Triggers triggers;
    private Subscription listener;
    private Subscription hover;
    private int hovered = -1;
    private Subscription panel;
    private Subscription overlay;
    private ChronoGoal stakes;
    private SuperpairsTier stake;
    private UltraBoard board;
    private Menu current;
    private int target;
    private int finished;
    private long record;
    private boolean reached;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        guard = context.service(ItemGuard.class);
        panels = context.service(MenuPanels.class);
        overlays = context.service(SlotOverlays.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(owner);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        tier = context.own(values.publish(TIER));
        phase = context.own(values.publish(PHASE));
        round = context.own(values.publish(ROUND));
        step = context.own(values.publish(STEP));
        next = context.own(values.publish(NEXT));
        goal = context.own(values.publish(GOAL));
        best = context.own(values.publish(BEST));
        context.own((Subscription) this::reset);
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            reset();
            stakes = null;
        }));
        for (var setting : List.of(NUMBERS, PANEL, MARK_NEXT, LOOK_AHEAD, FOLLOW, GOAL_LINE)) {
            context.own(settings.onChange(setting, ignored -> {
                if (board != null) refresh();
            }));
        }
        context.on(MenuChanged.class, this::changed);
        changed(new MenuChanged(context.service(SkyblockState.class).menu(), Optional.empty()));
    }

    private static final TitleMatch ADDON_TITLE = new TitleMatch(ExperimentPatterns.ADDON);
    private static final TitleMatch STAKES_TITLE = new TitleMatch(UltraPatterns.STAKES);

    private void changed(MenuChanged change) {
        Menu menu = change.menu().orElse(null);
        String title = menu == null ? "" : menu.title();
        if (menu == null && board == null) return;
        var addon = ADDON_TITLE.test(title) ? ExperimentPatterns.ADDON.compiled().matcher(title) : null;
        if (addon == null || !addon.matches() || !addon.group("task").equals("Ultrasequencer")) {
            if (board != null) {
                if ((menu == null && finished > 0) || SuperpairsPatterns.OVER.compiled().matcher(title).matches()) {
                    fire("finished", Map.of("tier", stake.id(), "rounds", (long) finished));
                }
                reset();
            }
            if (STAKES_TITLE.test(title)) {
                stakes = new ChronoGoal(menu, UltraPatterns.GOAL);
            }
            return;
        }
        if (change.opened() || board == null) {
            reset();
            stake = SuperpairsTier.of(addon.group("tier"));
            target = stakes != null && stakes.observed(stake) ? stakes.goal(stake) : fallback(stake);
            record = tracker.label("best." + stake.id())
                    .map(s -> ChronoFrame.number(s).orElse(0)).filter(n -> n > 0).orElse(0);
            board = new UltraBoard();
        }
        current = menu;
        var frame = UltraFrame.read(menu);
        var before = board.phase();
        if (frame.phase() == UltraFrame.Phase.WATCH && before != frame.phase()) {
            if (before == UltraFrame.Phase.REPEAT) complete();
            hovered = -1;
        }
        board.accept(frame);
        if (board.done() && board.round() > finished) complete();
        refresh();
        long number = board.round();
        if (before != board.phase() && board.phase() == UltraFrame.Phase.REPEAT && number > 0) {
            fire("round_started", Map.of("tier", stake.id(), "round", number));
        }
        if (!reached && number > target) {
            reached = true;
            fire("goal_reached", Map.of("tier", stake.id(), "round", number));
            if (settings.get(GOAL_LINE)) alerts.chat("Ultrasequencer goal reached: round " + target);
        }
    }

    static int fallback(SuperpairsTier tier) {
        return tier == SuperpairsTier.METAPHYSICAL ? 9 : 7;
    }

    private void fire(String name, Map<String, Object> fields) {
        triggers.fire(Id.of("items.ultra_" + name), fields);
    }

    private void complete() {
        finished = Math.max(finished, board.round());
        if (finished > record) {
            record = finished;
            tracker.setLabel("best." + stake.id(), Long.toString(record));
        }
    }

    // MENU has no slot. Observe the last rendered hover, which can lag a fast click.
    // Return empty for every item and action, including wrong clicks. Never change input.
    private void listen() {
        hover = panels.addHover(owner, (menu, item, shift) -> {
            if (menu == current) hovered = item.slot();
            return Element.EMPTY;
        });
        listener = guard.add(owner, (item, action) -> {
            if (action == ItemGuard.Action.MENU && hovered >= 0 && board != null) {
                int old = board.position();
                board.clicked(hovered);
                if (old != board.position()) {
                    if (board.done()) complete();
                    redraw();
                }
            }
            return Optional.empty();
        });
    }

    private void stopListening() {
        if (listener != null) listener.close();
        if (hover != null) hover.close();
        listener = hover = null;
        hovered = -1;
    }

    private void refresh() {
        if (settings.get(FOLLOW)) {
            if (listener == null) listen();
        } else {
            stopListening();
        }
        redraw();
    }

    private void redraw() {
        removeViews();
        boolean follow = settings.get(FOLLOW);
        tier.set(stake.id());
        goal.set((long) target);
        best.set(record);
        round.set((long) board.round());
        step.set((long) board.position());
        if (board.phase() == UltraFrame.Phase.NONE) return;
        phase.set(board.phase().name().toLowerCase(Locale.ROOT));
        if (follow && board.next() > 0) next.set((long) board.next());
        else next.clear();
        var marks = UltraMarks.marks(board, settings.get(NUMBERS), settings.get(MARK_NEXT),
                settings.get(LOOK_AHEAD), follow);
        if (!marks.isEmpty()) {
            overlay = overlays.addMenuSlots(owner, (item, menu) -> menu == current
                    ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
        }
        if (settings.get(PANEL)) {
            var card = UltraCard.panel(board, stake, target, stakes != null && stakes.observed(stake), follow);
            panel = panels.add(owner, contents -> contents.menu().orElse(null) == current ? card : Element.EMPTY);
        }
    }

    private void removeViews() {
        if (overlay != null) overlay.close();
        if (panel != null) panel.close();
        overlay = panel = null;
    }

    private void reset() {
        removeViews();
        stopListening();
        current = null;
        board = null;
        finished = 0;
        reached = false;

        for (var value : List.of(tier, phase, round, step, next, goal, best)) value.clear();
    }
}
