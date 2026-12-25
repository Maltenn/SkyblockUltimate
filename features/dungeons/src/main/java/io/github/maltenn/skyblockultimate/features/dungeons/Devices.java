package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DeviceBlocks.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.devices", islands = {"dungeon"})
public final class Devices implements Feature {
    private static final String ID = "dungeons.devices";
    private static final String BOW = "target_practice", LAMPS = "lights_on";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> SHOW_TARGETS = Setting.toggle(ID + ".targets", true);
    public static final Setting<Boolean> LIGHTS = Setting.toggle(ID + ".lights", true);
    public static final Setting<Boolean> MARKS_HIT = Setting.toggle(ID + ".marks_hit", true).onlyIf(SHOW_TARGETS);
    public static final Setting<String> COLOR_TARGET = Setting.color(ID + ".color_target", "FF9ECE6A").onlyIf(SHOW_TARGETS);
    public static final Setting<String> COLOR_HIT = Setting.color(ID + ".color_hit", "80F7768E").onlyIf(MARKS_HIT);
    public static final Setting<String> COLOR_LEVER = Setting.color(ID + ".color_lever", "FFE0AF68").onlyIf(LIGHTS);

    public static final ValueKey<String> AT = ValueKey.of("dungeon.device_at", String.class);
    public static final ValueKey<String> STATE = ValueKey.of("dungeon.device_state", String.class);
    public static final ValueKey<Long> HITS = ValueKey.of("dungeon.target_hits", Long.class);
    public static final ValueKey<Boolean> UP = ValueKey.of("dungeon.target_up", Boolean.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.lights_left", Long.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.device_card", Card.class);

    record Card(String title, String count, String hint, String label, Tone tone) {
        Element render() {
            return Ui.card(Ui.header(title, Ui.value(count, Tone.NEUTRAL)),
                    List.of(Ui.hint(hint), Ui.chip(label, tone)));
        }
    }

    private FeatureContext context;
    private Settings settings;
    private Triggers triggers;
    private InstantSource time;
    private Mobs mobs;
    private BlockChanges changes;
    private WorldShapes.Handle shapes;
    private DeviceMarks shown = DeviceMarks.EMPTY;
    private Subscription demand, plate, watch, levers, timer;
    private boolean polling;
    private String self = "";
    private TargetsBoard targets;
    private LightsBoard lights;
    private Output<String> at, state;
    private Output<Long> hits, left;
    private Output<Boolean> up;
    private Output<Card> card;

    private final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T last;

        Output(ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void update(T value) {
            if (Objects.equals(last, value)) return;
            last = value;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        changes = context.service(BlockChanges.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        at = new Output<>(AT);
        state = new Output<>(STATE);
        hits = new Output<>(HITS);
        up = new Output<>(UP);
        left = new Output<>(LEFT);
        card = new Output<>(CARD);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("dungeons.score", 80)
                .name("Target and lights devices").placement(Placement.below(Id.of("dungeons.arrow_align"), 4)).show(Show.ALWAYS)
                .content(v -> DungeonCard.alone(v, reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY)))
                .preview(CARD, DeviceCard.targets(4, true, false, false)).build()));
        context.own((Subscription) this::stop);
        new DevicePhase(context, this::arm, this::stop, this::chat);
        context.on(BlockChanged.class, this::change);
        context.on(MobsUpdated.class, this::read);
        for (var setting : List.of(HUD, SHOW_TARGETS, LIGHTS, MARKS_HIT, COLOR_TARGET, COLOR_HIT, COLOR_LEVER)) {
            context.own(settings.onChange(setting, ignored -> {
                if (demand == null) return;
                shown = null;
                configure();
                refresh(time.millis());
            }));
        }
    }

    private void arm() {
        if (demand != null) return;
        targets = new TargetsBoard();
        lights = new LightsBoard();
        demand = mobs.need();
        configure();
    }

    private void configure() {
        if (settings.get(SHOW_TARGETS)) {
            if (plate == null) plate = mobs.watchBlocks(Set.of(PLATE));
            if (watch == null || !polling && !changes.available()) {
                if (watch != null) watch.close();
                polling = !changes.available();
                watch = polling ? mobs.watchBlocks(Set.of(EMERALD), 24, 12) : changes.watch(TARGETS);
            }
        } else if (watch != null) {
            watch.close();
            plate.close();
            watch = plate = null;
            if (!targets.finished()) targets = new TargetsBoard();
        }
        if (settings.get(LIGHTS) && mobs.blockPoweredAvailable()) {
            if (levers == null) levers = mobs.watchBlocks(Set.of(LEVER));
        } else if (levers != null) {
            levers.close();
            levers = null;
            if (!lights.finished()) lights = new LightsBoard();
        }
    }

    private void stop() {
        if (demand == null) return;
        if (watch != null) watch.close();
        if (plate != null) plate.close();
        if (levers != null) levers.close();
        demand.close();
        demand = watch = plate = levers = null;
        self = "";
        targets = null;
        lights = null;
        refresh(time.millis());
    }

    private void read(MobsUpdated event) {
        if (demand == null) return;
        if (!event.self().isEmpty()) self = event.self();
        if (watch != null && !polling && !changes.available()
                || levers != null && !mobs.blockPoweredAvailable()) configure();
        long now = time.millis();
        var feet = mobs.player().orElse(null);
        if (feet != null) resetExpired(now);
        Vec3 underfoot = null;
        Set<Vec3> emeralds = polling ? new LinkedHashSet<>() : Set.of();
        var switches = new ArrayList<Vec3>();
        if (feet != null) for (var block : mobs.blocks()) {
            if (block.holder() != BlockSeen.Holder.PLACED) continue;
            var p = block.position();
            switch (block.block()) {
                case PLATE -> {
                    double dy = Math.floor(feet.y()) - p.y();
                    if (p.x() == Math.floor(feet.x()) && p.z() == Math.floor(feet.z())
                            && dy >= 0 && dy <= 1) underfoot = p;
                }
                case EMERALD -> { if (polling) emeralds.add(p); }
                case LEVER -> switches.add(p);
                default -> { }
            }
        }
        var names = mobs.nameTags();
        if (watch != null) {
            targets.observe(feet, underfoot, names, now);
            if (feet != null && polling && !targets.finished()) {
                long before = targets.hits();
                targets.poll(emeralds, now);
                if (targets.hits() > before) hit(now);
            }
        }
        if (levers != null) {
            // Mobs supplies feet. Use standing eye height for the proximity check.
            if (feet == null || targets.visible(now)) switches.clear();
            lights.read(feet == null ? null : feet.add(0, 1.62, 0), switches, names, mobs::blockPowered, now);
        }
        refresh(now);
    }

    private void change(BlockChanged e) {
        if (watch == null || polling || !TARGETS.contains(e.from())) return;
        if (BLUE.equals(e.from()) && EMERALD.equals(e.to())) {
            if (!targets.light(e.position(), e.atMillis())) return;
        } else if (BLUE.equals(e.to()) && targets.blue(e.position(), e.atMillis())) hit(e.atMillis());
        else return;
        refresh(e.atMillis());
    }

    private void hit(long now) {
        triggers.fire(Id.of("dungeon.target_hit"), Map.of("hits", targets.hits(), "seconds", targets.seconds(now)));
    }

    private void chat(String name) {
        if (demand == null) return;
        long now = time.millis();
        boolean own = name.equalsIgnoreCase(self);
        if (targets.visible(now)) targets.chat(own, now);
        else if (own && lights.visible(now)) lights.chat(now);
        else if (own) targets.chat(true, now);
        refresh(now);
    }

    private void resetExpired(long now) {
        if (!targets.expired(now)) return;
        long count = targets.hits();
        targets = new TargetsBoard();
        if (count > 0) triggers.fire(Id.of("dungeon.device_reset"), Map.of("device", BOW, "hits", count));
    }

    private void tick() {
        long now = time.millis();
        if (targets.expired(now)) resetExpired(now);
        else {
            if (!targets.visible(now)) lights.tick(now);
            if (!targets.finished() && !lights.finished()) return;
        }
        refresh(now);
    }

    private void done(DeviceBoard board, String device) {
        var event = board.takeCompletion();
        if (event == null) return;
        var fields = new HashMap<String, Object>();
        fields.put("device", device);
        fields.put("by_you", event.byYou());
        fields.put("how", event.how());
        fields.put("seconds", event.seconds());
        if (board == targets) fields.put("hits", targets.hits());
        triggers.fire(Id.of("dungeon.device_done"), fields);
    }

    private void refresh(long now) {
        boolean bow = watch != null && targets.visible(now);
        boolean lamps = !bow && levers != null && lights.visible(now);
        boolean finished = bow ? targets.finished() : lamps && lights.finished();
        boolean live = bow && !finished && targets.target() != null;
        at.update(bow ? BOW : lamps ? LAMPS : null);
        state.update(bow || lamps ? (finished ? "done" : "working") : null);
        hits.update(bow && targets.hits() > 0 ? targets.hits() : null);
        up.update(live ? true : null);
        left.update(lamps ? (long) lights.left().size() : null);
        card.update(!settings.get(HUD) ? null : bow ? DeviceCard.targets(targets.hits(), live, polling, finished)
                : lamps ? DeviceCard.lights(lights.left().size(), finished) : null);
        var next = bow ? new DeviceMarks(live ? targets.target() : null, Set.copyOf(targets.marks()), List.of())
                : lamps && !finished ? new DeviceMarks(null, Set.of(), lights.left()) : DeviceMarks.EMPTY;
        if (!next.equals(shown)) {
            shapes.set(next.shapes(settings), next.words(settings));
            shown = next;
        }
        boolean timed = demand != null && (bow || lamps || targets.started() && !targets.finished());
        if (timed && timer == null) timer = context.scheduler().every(5, this::tick);
        if (!timed && timer != null) {
            timer.close();
            timer = null;
        }
        if (demand != null) {
            done(targets, BOW);
            done(lights, LAMPS);
        }
    }
}
