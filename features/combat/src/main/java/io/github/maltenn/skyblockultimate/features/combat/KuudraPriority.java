package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraPrePatterns.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.combat.CratePriority.Advice;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.Collectors;

@RegisterFeature(id = "combat.kuudra_priority", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraPriority implements Feature {
    private static final int COLOR = 0xFFFFCA62;
    private static final String PREFIX = "combat.kuudra_priority.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Boolean> ADVANCED = Setting.toggle(PREFIX + "advanced", false).more();
    public static final Setting<String> PRE = Setting.choice(PREFIX + "pre", "auto", "auto", "triangle", "x", "equals", "slash");
    public static final Setting<Boolean> USE_CALLS = Setting.toggle(PREFIX + "use_calls", true).more();
    public static final Setting<Boolean> INFER = Setting.toggle(PREFIX + "infer", true).more();

    public static final ValueKey<String> SPOT = ValueKey.of("combat.kuudra_pre", String.class);
    public static final ValueKey<String> MISSING = ValueKey.of("combat.kuudra_missing", String.class);
    public static final ValueKey<String> PRIORITY = ValueKey.of("combat.kuudra_priority", String.class);
    public static final ValueKey<String> PICKUP = ValueKey.of("combat.kuudra_priority_pickup", String.class);
    public static final ValueKey<String> DROP = ValueKey.of("combat.kuudra_priority_drop", String.class);
    private static final ValueKey<Card> CARD = ValueKey.of("combat.kuudra_priority_card", Card.class);

    private Settings settings;
    private Values values;
    private Mobs mobs;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private Subscription need, blocks, timer;
    private FeatureContext context;
    private ValuePublisher<String> spot, missing, priority, pickup, drop;
    private ValuePublisher<Card> card;
    private PreWatch run;
    private String self = "";
    private Advice previous, drawn;
    private int announced;
    private final Set<CrateSpot> reported = EnumSet.noneOf(CrateSpot.class);

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        spot = context.own(values.publish(SPOT));
        missing = context.own(values.publish(MISSING));
        priority = context.own(values.publish(PRIORITY));
        pickup = context.own(values.publish(PICKUP));
        drop = context.own(values.publish(DROP));
        card = context.own(values.publish(CARD));
        context.own((Subscription) this::stop);
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.kuudra_priority")
                // The overview names the crate, so this card is for players who have the overview off.
                .takesTurns("combat.kuudra_overview", -10)
                .name("Kuudra crate order").placement(Placement.below(Id.of("combat.kuudra_supplies"), 4))
                .show(Show.WHEN_ACTIVE).activity(PRIORITY).happening(v -> v.get(CARD).isPresent())
                .content(KuudraPriority::content).preview(CARD, new Card("Square", "Shop", null, "Triangle", "Equals")).build()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), KuudraPatterns.ELLE, m -> elle(m.group("text"))));
        context.own(chat.on(context.featureId(), CALL, m -> {
            if (!here() || run.ended()) return;
            run.call(CrateSpot.parse(m.group("spot")));
            refresh();
        }));
        context.own(chat.on(context.featureId(), KuudraPatterns.RECOVERED, m -> {
            if (!here() || run.ended()) return;
            if (m.number("count") == m.number("total")) end();
            else if (self.equalsIgnoreCase(m.group("player"))) {
                run.delivered();
                refresh();
            }
        }));
        context.on(MobsUpdated.class, event -> {
            if (need == null || !here()) return;
            self = event.self();
            long before = run.revision();
            run.scan(clock.millis(), mobs.player().orElse(null), mobs.blocks(), mobs.nameTags());
            if (run.revision() != before) refresh();
        });
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.PROFILE_ID, SkyblockValues.ISLAND))
            context.own(values.observe(key, v -> reset()));
        for (var key : List.of(HUD, TITLE, SOUND, MARKERS, ADVANCED, PRE, USE_CALLS, INFER))
            context.own(settings.onChange(key, v -> configure()));
        reset();
    }

    private boolean here() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("kuudras_hollow"::equals).isPresent();
    }

    private void elle(String text) {
        if (!here()) return;
        if (START.compiled().matcher(text).matches()) {
            reset();
            start();
            return;
        }
        if (run.ended()) return;
        for (var pattern : List.of(KuudraPatterns.COLLECTED, KuudraPatterns.READY,
                KuudraPatterns.LAIR, KuudraPatterns.CLEARED, KuudraPatterns.END)) {
            if (pattern.compiled().matcher(text).matches()) {
                end();
                return;
            }
        }
        if (WINDOW.compiled().matcher(text).matches()) {
            start();
            run.platform(mobs.player().orElse(null));
        // A lava line on its own can be a mid-run baseline. Wait for a fresh run or pre signal.
        } else if (FELL.compiled().matcher(text).matches()
                || need != null && KuudraPatterns.SUPPLIES.compiled().matcher(text).matches()) {
            start();
            if (!run.fell()) {
                run.fall(clock.millis());
                timer = context.scheduler().every(2, () -> {
                    long before = run.revision();
                    run.advance(clock.millis());
                    if (run.revision() != before) refresh();
                });
            }
        }
        refresh();
    }

    private void start() {
        if (need != null) return;
        need = mobs.need();
        blocks = mobs.watchBlocks(PreWatch.BLOCKS);
    }

    private void stop() {
        if (timer != null) timer.close();
        if (blocks != null) blocks.close();
        if (need != null) need.close();
        timer = blocks = need = null;
    }

    private void end() {
        stop();
        run.end();
        refresh();
    }

    private void reset() {
        if (run != null) end();
        run = new PreWatch();
        self = "";
        announced = 0;
        configure();
    }

    private void configure() {
        if (run == null || !here()) return;
        run.configure(CrateSpot.parse(settings.get(PRE)), settings.get(ADVANCED),
                settings.get(USE_CALLS), settings.get(INFER));
        refresh();
    }

    private <T> boolean update(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return false;
        if (value == null) publisher.clear();
        else publisher.set(value);
        return true;
    }

    private void refresh() {
        var pre = run.pre();
        if (update(SPOT, spot, pre == null ? null : pre.id) && pre != null)
            triggers.fire(Id.of("combat.kuudra_pre_set"), Map.of("spot", pre.id, "late", run.late(), "manual", run.manual()));
        var absent = run.missing();
        update(MISSING, missing, absent.isEmpty() ? null :
                absent.keySet().stream().map(s -> s.id).collect(Collectors.joining(",")));
        reported.retainAll(absent.keySet());
        absent.forEach((s, source) -> {
            if (reported.add(s)) triggers.fire(Id.of("combat.kuudra_crate_missing"), Map.of("spot", s.id, "source", source));
        });
        var next = run.advice();
        if (!Objects.equals(previous, next)) {
            update(PRIORITY, priority, next == null ? null : next.text());
            update(PICKUP, pickup, next == null ? null : next.pickup().id);
            update(DROP, drop, next == null ? null : next.placeOn().map(s -> s.id).orElse(null));
            if (next != null) {
                triggers.fire(Id.of("combat.kuudra_priority_advice"), Map.of("pickup", next.pickup().id,
                        "drop", next.placeOn().map(s -> s.id).orElse(""), "text", next.text(), "step", (long) run.step()));
                if (announced < run.step()) {
                    if (settings.get(TITLE)) alerts.title(next.text(), 2);
                    if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                }
                announced = run.step();
            } else if (run.done() != null) {
                triggers.fire(Id.of("combat.kuudra_priority_done"), Map.of("pickup", previous.pickup().id, "how", run.done()));
            }
            previous = next;
        }
        update(CARD, card, next == null || !settings.get(HUD) ? null : new Card(
                next.pickup().label + next.second().map(s -> " and " + s.label).orElse(""),
                next.placeOn().map(s -> s.label).orElse(null), next.then().map(s -> s.label).orElse(null),
                absent.keySet().stream().map(s -> s.label).collect(Collectors.joining(", ")), pre.label));
        draw(settings.get(MARKERS) ? next : null);
    }

    private void draw(Advice next) {
        if (Objects.equals(drawn, next)) return;
        drawn = next;
        var labels = new ArrayList<Shape>();
        if (next != null) {
            labels.add(new Shape.Label(next.pickup().pickup.add(0, 3, 0), next.pickup().label, COLOR, false, true));
            next.placeOn().flatMap(s -> s.drop).ifPresent(point ->
                    labels.add(new Shape.Label(point.add(0, 2, 0), "Place here", COLOR, false, false)));
        }
        shapes.set(List.copyOf(labels));
    }

    private record Card(String pickup, String place, String then, String missing, String pre) {
        Element render() {
            var rows = new ArrayList<Element>();
            if (place != null) rows.add(Ui.row("Place at", place));
            if (then != null) rows.add(Ui.row("Then", then));
            rows.add(Ui.row("No crate at", missing));
            rows.add(Ui.row("Start spot", pre));
            return Ui.card(Ui.header("Crate", Ui.value(pickup)), rows);
        }
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(Card::render).orElse(Element.EMPTY);
    }
}
