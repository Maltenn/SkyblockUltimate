package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@RegisterFeature(id = "combat.kuudra_supplies", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraSupplies implements Feature {
    private static final String PREFIX = "combat.kuudra_supplies.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<String> SHOW = Setting.choice(PREFIX + "show", "all", "all", "nearest").onlyIf(MARKERS);
    public static final Setting<Boolean> DROP_SPOTS = Setting.toggle(PREFIX + "drop_spots", true);
    public static final Setting<Boolean> FUEL = Setting.toggle(PREFIX + "fuel", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", false).onlyIf(MARKERS);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> ALERT_DONE = Setting.toggle(PREFIX + "alert_done", true);
    public static final Setting<String> TIMES = Setting.choice(PREFIX + "times", "after", "after", "live", "off");
    public static final Setting<String> COLOR_PILE = Setting.color(PREFIX + "color_pile", "FFFFAA00").onlyIf(MARKERS);
    public static final Setting<String> COLOR_TARGET = Setting.color(PREFIX + "color_target", "FF55FFFF").onlyIf(MARKERS);
    public static final Setting<String> COLOR_DROP = Setting.color(PREFIX + "color_drop", "FF55FF55").onlyIf(DROP_SPOTS);

    public static final ValueKey<String> PHASE = ValueKey.of("combat.kuudra_phase", String.class);
    public static final ValueKey<Long> DONE = ValueKey.of("combat.kuudra_supplies_done", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("combat.kuudra_supplies_total", Long.class);
    public static final ValueKey<Long> PILES = ValueKey.of("combat.kuudra_piles", Long.class);
    public static final ValueKey<Boolean> CARRYING = ValueKey.of("combat.kuudra_carrying", Boolean.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("combat.kuudra_target_distance", Double.class);
    static final ValueKey<String> SELF = ValueKey.of("combat.kuudra_self", String.class);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of("combat.kuudra_supplies_visible", Boolean.class);
    record Times(List<SupplyTimes.Row> rows) {}
    static final ValueKey<Times> SHOWN_TIMES = ValueKey.of("combat.kuudra_supply_times", Times.class);
    private static final Map<Values, SupplyRun.Arena> SESSIONS = new WeakHashMap<>();

    private ValuePublisher<String> phase;
    private ValuePublisher<Long> done, total, piles;
    private ValuePublisher<Boolean> carrying, visible;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Times> shownTimes;
    private final SupplyTimes times = new SupplyTimes();
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private Mobs mobs;
    private Subscription watch;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private SupplyRun run;
    private String self = "";
    private SupplyRun.Phase last = SupplyRun.Phase.ARRIVAL;
    private boolean completed;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        run = new SupplyRun(SESSIONS.computeIfAbsent(values, ignored -> new SupplyRun.Arena(CrateSpot.drops())));
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        var clock = context.service(InstantSource.class);
        var alerts = context.service(Alerts.class);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        context.own((Subscription) this::stopWatching);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        drawn = List.of();
        phase = context.own(values.publish(PHASE));
        done = context.own(values.publish(DONE));
        total = context.own(values.publish(TOTAL));
        piles = context.own(values.publish(PILES));
        carrying = context.own(values.publish(CARRYING));
        distance = context.own(values.publish(DISTANCE));
        visible = context.own(values.publish(VISIBLE));
        shownTimes = context.own(values.publish(SHOWN_TIMES));
        context.own(settings.onChange(TIMES, ignored -> showTimes()));
        var name = context.own(values.publish(SELF));
        context.on(MobsUpdated.class, event -> {
            if (!event.self().equals(self)) {
                self = event.self();
                name.set(self);
            }
            mobs.player().ifPresent(player -> run.scan(
                    mobs.blocks(), mobs::holderYaw, mobs.nameTags(), player, clock.instant()));
            refresh();
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), KuudraPatterns.ELLE, match -> {
            String line = match.group("text");
            if (KuudraPrePatterns.START.compiled().matcher(line).matches()) {
                times.start(clock.millis());
                if (last == SupplyRun.Phase.DONE) {
                    run = new SupplyRun(SESSIONS.get(values));
                    completed = false;
                }
            }
            run.elle(line, KuudraPatterns.tier(values));
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.DOWN, match -> {
            run.finish();
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.PICKED, match -> {
            run.picked(clock.instant());
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.SLIPPED, match -> {
            run.emptyHands();
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.CELL, match -> {
            if (!KuudraPatterns.fuelTier(values)) return;
            run.picked(clock.instant());
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.FUEL, match -> {
            if (!KuudraPatterns.fuelTier(values) || !match.group("player").equalsIgnoreCase(self)) return;
            run.emptyHands();
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.RECOVERED, match -> {
            String player = match.group("player");
            long count = match.number("count");
            long outOf = match.number("total");
            boolean mine = run.recovered(player, count, outOf, self);
            long now = clock.millis();
            times.recovered(count, player, mine, now);
            refresh();
            var data = new HashMap<String, Object>(Map.of(
                    "player", player, "count", count, "total", outOf, "self", mine));
            times.seconds(now).ifPresent(since -> data.put("seconds", since));
            triggers.fire(Id.of("combat.kuudra_supply_recovered"), Map.copyOf(data));
            if (!completed && last == SupplyRun.Phase.BUILD) {
                completed = true;
                if (settings.get(ALERT_DONE)) alerts.notice("minecraft:chest", "Supplies done", 3);
            }
        }));
        refresh();
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.kuudra_supplies")
                .name("Kuudra supplies").placement(Placement.below(Id.of("combat.kuudra_poison"), 4))
                .show(Show.ALWAYS).content(KuudraSupplies::content)
                .preview(VISIBLE, true).preview(PHASE, "supplies").preview(DONE, 3L).preview(TOTAL, 6L)
                .preview(SHOWN_TIMES, new Times(List.of()))
                .preview(CARRYING, true).preview(DISTANCE, 15.2).build()));
    }

    private void stopWatching() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void showTimes() {
        String mode = settings.get(TIMES);
        var phase = run.snapshot().phase();
        boolean show = phase == SupplyRun.Phase.BUILD && !mode.equals("off")
                || phase == SupplyRun.Phase.SUPPLIES && mode.equals("live");
        if (!show || times.rows().isEmpty()) shownTimes.clear();
        else shownTimes.set(new Times(times.rows()));
    }

    private int color(Setting<String> key) {
        return ColorCode.of(settings.get(key), key);
    }

    /** The drop Crate priority asks for, when it asks for one. */
    private Vec3 wanted() {
        return values.get(KuudraPriority.DROP).map(CrateSpot::parse).flatMap(spot -> spot.drop).orElse(null);
    }

    private SupplyGuide.Options options() {
        return new SupplyGuide.Options(settings.get(MARKERS), settings.get(SHOW).equals("nearest"),
                settings.get(DROP_SPOTS), settings.get(FUEL), settings.get(LINE),
                color(COLOR_PILE), color(COLOR_TARGET), color(COLOR_DROP));
    }

    private void refresh() {
        var state = run.snapshot();
        var current = state.phase();
        if (current.hauling() || current == SupplyRun.Phase.ARRIVAL) {
            if (watch == null) watch = mobs.watchBlocks(SupplyRun.PILE_BLOCKS);
        } else stopWatching();

        phase.set(current.id);
        showTimes();
        done.set(state.delivered());
        total.set(state.total());
        piles.set((long) state.piles().size());
        carrying.set(state.carrying());
        visible.set(settings.get(HUD) && (current != SupplyRun.Phase.FUEL || settings.get(FUEL)));
        var player = current.hauling() ? mobs.player().orElse(null) : null;
        var guide = player == null ? SupplyGuide.EMPTY : SupplyGuide.draw(state, player, options(), wanted());
        // New shapes make the whole world's list again, so only hand over what differs.
        if (!guide.shapes().equals(drawn)) {
            drawn = guide.shapes();
            shapes.set(drawn);
        }
        var target = guide.target();
        if (target.kind() == SupplyGuide.Kind.NONE) distance.clear();
        else distance.set(Math.round(target.distance() * 10) / 10.0);
        if (current != last) {
            last = current;
            triggers.fire(Id.of("combat.kuudra_phase"), Map.of("phase", current.id));
        }
    }

    static Element content(ValueReader reader) {
        String phase = reader.get(PHASE).orElse("");
        boolean fuel = phase.equals("fuel");
        if (!reader.get(VISIBLE).orElse(false)
                || !(fuel || phase.equals("build") || phase.equals("supplies"))) return Element.EMPTY;
        boolean carrying = reader.get(CARRYING).orElse(false);
        Tone tone = phase.equals("build") ? Tone.SUCCESS : Tone.NEUTRAL;
        String count = fuel ? reader.get(PILES).orElse(0L).toString()
                : reader.get(DONE).orElse(0L) + "/" + reader.get(TOTAL).orElse(6L);
        var rows = new ArrayList<Element>();
        boolean fuelTier = KuudraPatterns.fuelTier(reader);
        if (phase.equals("build") && !(fuelTier && KuudraOverviewCard.names(reader))) rows.add(Ui.row("Phase", "Build"));
        boolean cells = fuel && fuelTier;
        var times = reader.get(SHOWN_TIMES).map(Times::rows).orElse(List.of());
        // Nothing is left to fetch while the times show after the last supply.
        if (times.isEmpty() || !phase.equals("build")) {
            rows.add(Ui.row(cells ? "Nearest fuel" : "Nearest crate", reader.get(DISTANCE).map(d -> d + " m").orElse("Not seen")));
        }
        if (carrying) rows.add(Ui.line(cells ? "Carrying a Fuel Cell" : "Carrying a crate"));
        for (var time : times) {
            rows.add(Ui.row(time.mine() ? "You" : time.player(), FightRecords.time(time.millis()),
                    time.mine() ? Tone.ACCENT : Tone.NEUTRAL));
        }
        return Ui.card(Ui.header(fuel ? "Fuel" : "Supplies", Ui.value(count, tone)), rows);
    }
}
