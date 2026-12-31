package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "world.rift_kloon", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftKloon implements Feature {
    private static final String PREFIX = "world.rift_kloon.";
    public static final Setting<Boolean> SOLVER = Setting.toggle(PREFIX + "solver", true);
    public static final Setting<Boolean> COLOR_GUIDE = Setting.toggle(PREFIX + "color_guide", true);
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> DONE_ALERT = Setting.toggle(PREFIX + "done_alert", false);
    static final Setting<String> DONE = Setting.text(PREFIX + "done", "");
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");

    static final ValueKey<Long> COUNT = ValueKey.of("world.kloon_done", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("world.kloon_left", Long.class);
    static final ValueKey<String> NEXT = ValueKey.of("world.kloon_next", String.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.kloon_next_distance", Double.class);
    static final ValueKey<Boolean> VISOR = ValueKey.of("world.kloon_visor", Boolean.class);
    static final ValueKey<Long> ROWS = ValueKey.of("world.kloon_rows_aligned", Long.class);
    static final Id ALIGNED = Id.of("world.kloon_aligned");
    static final Id TERMINAL = Id.of("world.kloon_terminal");
    static final Id ALL_DONE = Id.of("world.kloon_all_done");
    private static final ValueKey<Card> CARD = ValueKey.of("world.kloon_card", Card.class);

    private record Card(int done, String next, int unknown) {
        Element render() {
            var rows = new ArrayList<Element>();
            if (!next.isEmpty()) rows.add(Ui.row("Next", next));
            if (unknown > 0) rows.add(Ui.row("Place unknown", Span.of(Integer.toString(unknown), ThemeTokens.HUD_LABEL)));
            return Ui.card(Ui.header("Kloon terminals", Ui.value(done + "/8", done == 8 ? Tone.SUCCESS : Tone.NEUTRAL)), rows);
        }
    }

    private FeatureContext context;
    private SkyblockState game;
    private Values values;
    private Settings settings;
    private PlayerPosition player;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> count, left, rows;
    private ValuePublisher<Boolean> visor;
    private ValuePublisher<String> next;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Card> card;
    private Subscription timer, overlay;
    private KloonBook book;
    private String profile;
    private Set<KloonColor> completed;
    private KloonColor nearest;
    private double lastDistance = Double.NaN;
    private int unknown;
    private boolean worn, saving, hinted;
    private KloonBoard board;
    private Map<Integer, SlotDecoration> marks = Map.of();

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        game = context.service(SkyblockState.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        player = context.service(PlayerPosition.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        count = context.own(values.publish(COUNT));
        left = context.own(values.publish(LEFT));
        rows = context.own(values.publish(ROWS));
        visor = context.own(values.publish(VISOR));
        next = context.own(values.publish(NEXT));
        distance = context.own(values.publish(DISTANCE));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("world.rift_kloon").name("Kloon terminals")
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 80)).takesTurns("world.mirror_routes", 5).show(Show.WHEN_ACTIVE)
                .activity(COUNT, NEXT).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(CARD, new Card(3, "Red · 12 m", 0)).build()));
        context.own(() -> {
            removeOverlay();
            if (timer != null) timer.close();
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), KloonPatterns.SET,
                match -> finish(KloonColor.parse(match.group("color")))));
        context.on(MenuChanged.class, change -> menu(change.opened(), true));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            removeOverlay();
            board = null;
            rows.clear();
            refresh();
        }));
        context.own(values.observe(SkyblockValues.ARMOR_HELMET, ignored -> helmet()));
        for (var setting : List.of(SOLVER, COLOR_GUIDE))
            context.own(settings.onChange(setting, ignored -> menu(false, false)));
        context.own(settings.onChange(MARKERS, ignored -> draw()));
        context.own(settings.onChange(HUD, ignored -> show()));
        for (var setting : List.of(DONE, LEARNED))
            context.own(settings.onChange(setting, ignored -> {
                if (!saving) {
                    reload();
                    refresh();
                    menu(false, false);
                }
            }));
        reload();
        helmet();
        menu(true, false);
    }

    private void reload() {
        book = new KloonBook(settings.get(DONE), settings.get(LEARNED));
    }

    private void removeOverlay() {
        if (overlay != null) overlay.close();
        overlay = null;
        marks = Map.of();
    }

    private void menu(boolean opened, boolean live) {
        var menu = game.menu().orElse(null);
        if (opened || menu == null) {
            hinted = false;
            board = null;
        }
        if (!live) removeOverlay();
        var current = menu != null && settings.get(SOLVER) ? KloonBoard.read(menu) : null;
        marks = Map.of();
        if (current != null) {
            rows.set((long) Integer.bitCount(current.aligned()));
            marks = current.marks();
            int turned = current.newlyAligned(board);
            if (live) {
                for (int r = 0; r < 5; r++)
                    if ((turned & (1 << r)) != 0) triggers.fire(ALIGNED, Map.of("row", r + 1L));
            }
            // The open packet has no contents. Baseline the first actual board.
            board = menu.items().isEmpty() ? null : current;
        } else {
            if (board != null || values.get(ROWS).isPresent()) rows.clear();
            board = null;
            if (menu != null && settings.get(COLOR_GUIDE)
                    && KloonPatterns.PICKER.compiled().matcher(menu.title()).matches()) {
                var target = book.nearest(player.feet().orElse(null), Set.of(), 8);
                if (target != null) {
                    marks = KloonBoard.picker(menu, target);
                    if (!hinted && live) alerts.urgent("Pick " + target.label, 3);
                    hinted = true;
                }
            }
        }
        if (marks.isEmpty()) removeOverlay();
        else if (overlay == null) {
            overlay = context.service(SlotOverlays.class).addMenuSlots(context.featureId(),
                    (item, snapshot) -> snapshot == game.menu().orElse(null)
                            ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty());
        }
    }

    private void finish(KloonColor color) {
        if (color == null) return;
        boolean added = book.finish(profile, color);
        boolean learned = book.learn(color, player.feet().orElse(null), values.get(SkyblockValues.AREA).orElse(""));
        if (!added && !learned) return;
        saving = true;
        try {
            if (learned) settings.set(LEARNED, book.encodeLearned());
            if (added) settings.set(DONE, book.encodeDone());
        } finally {
            saving = false;
        }
        refresh();
        if (!added) return;
        long total = completed.size();
        if (settings.get(DONE_ALERT)) {
            alerts.asked(color.label + " terminal done · " + total + "/8", 2);
            if (total == 8) alerts.notice("minecraft:observer", "All Kloon terminals done", 3.0);
        }
        triggers.fire(TERMINAL, Map.of("color", color.label, "done", total, "left", 8 - total));
        if (total == 8) triggers.fire(ALL_DONE, Map.of());
    }

    private void helmet() {
        // SkyHanni KloonHacking.kt checks this SkyBlock item id.
        boolean wearing = values.get(SkyblockValues.ARMOR_HELMET)
                .filter(item -> "RETRO_ENCABULATING_VISOR".equals(item.id())).isPresent();
        if (completed != null && wearing == worn) return;
        worn = wearing;
        visor.set(worn);
        refresh();
    }

    private void refresh() {
        profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        completed = book.done(profile);
        if (completed.isEmpty()) count.clear();
        else count.set((long) completed.size());
        if (worn) left.set(8L - completed.size());
        else left.clear();
        unknown = 0;
        for (var color : KloonColor.ALL)
            if (!completed.contains(color) && book.position(color) == null) unknown++;
        if (timer != null) timer.close();
        timer = worn && completed.size() + unknown < 8 ? context.scheduler().every(10, () -> sample(false)) : null;
        sample(true);
    }

    private void sample(boolean rebuild) {
        var feet = timer == null ? null : player.feet().orElse(null);
        var target = book.nearest(feet, completed, Double.POSITIVE_INFINITY);
        boolean changed = target != nearest;
        if (changed) {
            nearest = target;
            if (target == null) {
                next.clear();
                distance.clear();
                lastDistance = Double.NaN;
            } else next.set(target.label);
        }
        if (target != null) {
            double metres = feet.distanceTo(book.position(target));
            if (changed || Math.abs(metres - lastDistance) >= .5) {
                lastDistance = metres;
                distance.set(metres);
                if (!rebuild && !changed) show();
            }
        }
        if (rebuild || changed) {
            draw();
            show();
        }
    }

    private void show() {
        if (!worn || completed.size() == 8 || !settings.get(HUD)) {
            card.clear();
            return;
        }
        String hint = nearest == null ? "" : nearest.label + " · " + Math.round(lastDistance) + " m";
        card.set(new Card(completed.size(), hint, unknown));
    }

    private void draw() {
        if (!worn || !settings.get(MARKERS) || completed.size() == 8) {
            shapes.set(List.of());
            return;
        }
        var result = new ArrayList<Shape>();
        for (var color : KloonColor.ALL) {
            var point = book.position(color);
            if (point == null || completed.contains(color)) continue;
            var box = new Box(point.add(-.5, 0, -.5), point.add(.5, 1, .5));
            result.add(new Shape.Outline(box, color.argb, false, false));
            if (color == nearest) {
                result.add(new Shape.Label(point.add(0, 1.3, 0), color.label, color.argb, false, true));
                result.add(new Shape.Beam(point, color.argb));
            }
        }
        shapes.set(result);
    }
}
