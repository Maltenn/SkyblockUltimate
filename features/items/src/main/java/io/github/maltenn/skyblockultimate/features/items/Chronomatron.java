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

@RegisterFeature(id = "items.chronomatron")
public final class Chronomatron implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.chronomatron.panel", true);
    public static final Setting<Boolean> MARK_NEXT = Setting.toggle("items.chronomatron.mark_next", true);
    public static final Setting<Boolean> LOOK_AHEAD = Setting.toggle("items.chronomatron.look_ahead", true).onlyIf(MARK_NEXT);
    public static final Setting<Boolean> FOLLOW = Setting.toggle("items.chronomatron.follow", true);
    public static final Setting<Boolean> GOAL_LINE = Setting.toggle("items.chronomatron.goal_line", false);

    public static final ValueKey<String> TIER = ValueKey.of("items.chrono_tier", String.class);
    public static final ValueKey<String> PHASE = ValueKey.of("items.chrono_phase", String.class);
    public static final ValueKey<Long> ROUND = ValueKey.of("items.chrono_round", Long.class);
    public static final ValueKey<Long> LENGTH = ValueKey.of("items.chrono_length", Long.class);
    public static final ValueKey<Long> STEP = ValueKey.of("items.chrono_step", Long.class);
    public static final ValueKey<String> NEXT = ValueKey.of("items.chrono_next", String.class);
    public static final ValueKey<Long> GOAL = ValueKey.of("items.chrono_goal", Long.class);
    public static final ValueKey<Long> BEST = ValueKey.of("items.chrono_best", Long.class);
    private ValuePublisher<String> tier;
    private ValuePublisher<String> phase;
    private ValuePublisher<Long> round;
    private ValuePublisher<Long> length;
    private ValuePublisher<Long> step;
    private ValuePublisher<String> next;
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
    private Subscription panel;
    private Subscription overlay;
    private ChronoGoal stakes;
    private SuperpairsTier stake;
    private ChronoBoard board;
    private ChronoMarks buttons;
    private Menu current;
    private int target;
    private int finished;
    private long record;
    private boolean reached;
    private boolean started;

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
        length = context.own(values.publish(LENGTH));
        step = context.own(values.publish(STEP));
        next = context.own(values.publish(NEXT));
        goal = context.own(values.publish(GOAL));
        best = context.own(values.publish(BEST));
        context.own((Subscription) this::reset);
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            reset();
            stakes = null;
        }));
        for (var setting : List.of(PANEL, MARK_NEXT, LOOK_AHEAD, FOLLOW, GOAL_LINE)) {
            context.own(settings.onChange(setting, ignored -> {
                if (board != null) refresh();
            }));
        }
        context.on(MenuChanged.class, this::changed);
        changed(new MenuChanged(context.service(SkyblockState.class).menu(), Optional.empty()));
    }

    private static final TitleMatch ADDON_TITLE = new TitleMatch(ExperimentPatterns.ADDON);
    private static final TitleMatch STAKES_TITLE = new TitleMatch(ChronomatronPatterns.STAKES);

    private void changed(MenuChanged change) {
        Menu menu = change.menu().orElse(null);
        String title = menu == null ? "" : menu.title();
        if (menu == null && board == null) return;
        var addon = ADDON_TITLE.test(title) ? ExperimentPatterns.ADDON.compiled().matcher(title) : null;
        if (addon == null || !addon.matches() || !addon.group("task").equals("Chronomatron")) {
            if (board != null) {
                if ((menu == null && finished > 0) || SuperpairsPatterns.OVER.compiled().matcher(title).matches()) {
                    fire("finished", Map.of("tier", stake.id(), "rounds", (long) finished));
                }
                reset();
            }
            if (STAKES_TITLE.test(title)) stakes = new ChronoGoal(menu);
            return;
        }
        if (change.opened() || board == null) {
            reset();
            stake = SuperpairsTier.of(addon.group("tier"));
            target = stakes == null ? ChronoGoal.fallback(stake) : stakes.goal(stake);
            record = tracker.label("best." + stake.id()).map(s -> ChronoFrame.number(s).orElse(0)).orElse(0);
            board = new ChronoBoard();
        }
        current = menu;
        buttons = new ChronoMarks();
        var frame = ChronoFrame.read(menu, buttons);
        var before = board.phase();
        if (before == ChronoFrame.Phase.REPEAT && frame.phase() == ChronoFrame.Phase.WATCH) {
            complete();
            started = false;
        }
        board.accept(frame);
        refresh();
        if (board.phase() == ChronoFrame.Phase.NONE) return;
        long number = board.round();
        var fields = Map.<String, Object>of("tier", stake.id(), "round", number);
        if (!started && number > 0) {
            started = true;
            fire("round_started", fields);
        }
        if (before != board.phase() && board.phase() == ChronoFrame.Phase.REPEAT) {
            fire("repeat", Map.of("tier", stake.id(), "round", number,
                    "length", (long) board.sequence().size(), "trusted", board.trusted()));
        }
        if (!reached && number > target) {
            reached = true;
            fire("goal_reached", fields);
            if (settings.get(GOAL_LINE)) alerts.chat("Chronomatron goal reached: round " + target);
        }
    }

    private void fire(String name, Map<String, Object> fields) {
        triggers.fire(Id.of("items.chrono_" + name), fields);
    }

    private void complete() {
        finished = Math.max(finished, board.round());
        if (finished > record) {
            record = finished;
            tracker.setLabel("best." + stake.id(), Long.toString(record));
        }
    }

    // Listen only to MENU clicks with a unique colour for this name. Always pass through
    // every action unchanged, including wrong clicks and ambiguous or missing buttons.
    private void listen() {
        listener = guard.add(owner, (item, action) -> {
            if (action == ItemGuard.Action.MENU && board != null) {
                int old = board.position();
                buttons.button(item.name()).ifPresent(board::clicked);
                if (old != board.position()) {
                    if (board.done()) complete();
                    redraw();
                }
            }
            return Optional.empty();
        });
    }

    private void refresh() {
        if (settings.get(FOLLOW)) {
            if (listener == null) listen();
        } else if (listener != null) {
            listener.close();
            listener = null;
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
        length.set((long) board.sequence().size());
        step.set((long) board.position());
        if (board.phase() == ChronoFrame.Phase.NONE) return;
        phase.set(board.phase().name().toLowerCase(Locale.ROOT));
        if (follow && board.next().isPresent()) next.set(board.next().get().label());
        else next.clear();
        if (follow && settings.get(MARK_NEXT) && board.next().isPresent()) {
            var marks = buttons.marks(board, settings.get(LOOK_AHEAD));
            overlay = overlays.addMenuSlots(owner, (item, menu) -> menu == current
                    ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
        }
        if (settings.get(PANEL)) {
            var card = ChronoCard.panel(board, stake, target, stakes != null && stakes.observed(stake), follow);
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
        if (listener != null) listener.close();
        listener = null;
        current = null;
        board = null;
        buttons = null;
        finished = 0;
        reached = started = false;
        for (var value : List.of(tier, phase, round, length, step, next, goal, best)) value.clear();
    }
}
