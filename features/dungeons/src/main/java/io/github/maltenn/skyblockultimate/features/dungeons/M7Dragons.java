package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.m7_dragons", islands = {"dungeon"}, enabledByDefault = true)
public final class M7Dragons implements Feature {
    private static final String ICE = "minecraft:packed_ice";
    /** What a Blessing of Time adds to Power when a party decides about a split. */
    private static final double TIME_POWER = 2.5;
    private static final String ID = "dungeons.m7_dragons";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> BOXES = Setting.toggle(ID + ".boxes", true);
    public static final Setting<Boolean> TIMERS = Setting.toggle(ID + ".timers", true);
    public static final Setting<Boolean> HEALTH_LABELS = Setting.toggle(ID + ".health_labels", false).more();
    public static final Setting<Boolean> GUIDE_LINE = Setting.toggle(ID + ".guide_line", false).more();
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<Boolean> DANGER = Setting.toggle(ID + ".danger", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Boolean> KILL_LINE = Setting.toggle(ID + ".kill_line", false).more();
    public static final Setting<String> UNIT = Setting.choice(ID + ".unit", "seconds", "seconds", "ticks").more();
    public static final Setting<String> ORDER = Setting.text(ID + ".order", DragonKind.SPLIT);
    public static final Setting<String> TOGETHER = Setting.text(ID + ".together", DragonKind.TOGETHER).more();
    public static final Setting<String> SIDE = Setting.choice(ID + ".side", "auto", "auto", "first", "second", "none");
    public static final Setting<String> HEALER_SIDE = Setting.choice(ID + ".healer_side", "first", "first", "second");
    public static final Setting<Long> SPLIT_TICKS = Setting.wholeNumber(ID + ".split_ticks", 10, 0, 40);
    public static final Setting<Long> SPLIT_POWER = Setting.wholeNumber(ID + ".split_power", 22, 0, 100);
    public static final Setting<Long> SPLIT_PURPLE = Setting.wholeNumber(ID + ".split_power_purple", 19, 0, 100).more();
    public static final Setting<Boolean> MISSED_LINE = Setting.toggle(ID + ".missed_line", true).more();
    public static final Setting<Boolean> SPRAY = Setting.toggle(ID + ".spray", true).more();
    public static final Setting<Boolean> HIDE_TINT = Setting.toggle(ID + ".hide_tint", true);

    static final ValueKey<String> PRIORITY = ValueKey.of("dungeon.dragon_priority", String.class);
    static final ValueKey<Long> PRIORITY_TICKS = ValueKey.of("dungeon.dragon_priority_ticks", Long.class);
    static final ValueKey<Long> PRIORITY_HEALTH = ValueKey.of("dungeon.dragon_priority_health", Long.class);
    static final ValueKey<Long> ALIVE = ValueKey.of("dungeon.dragons_alive", Long.class);
    static final ValueKey<Long> SPAWNING = ValueKey.of("dungeon.dragons_spawning", Long.class);
    static final ValueKey<String> LAST = ValueKey.of("dungeon.dragon_last", String.class);
    static final ValueKey<Double> LAST_SECONDS = ValueKey.of("dungeon.dragon_last_seconds", Double.class);
    static final ValueKey<Double> BEST = ValueKey.of("dungeon.dragon_best", Double.class);
    static final ValueKey<DragonCard> CARD = ValueKey.of("dungeon.dragon_card", DragonCard.class);
    static final ValueKey<Long> DONE = ValueKey.of("dungeon.dragons_done", Long.class);
    static final ValueKey<Long> TIME = ValueKey.of("dungeon.blessing_time", Long.class);
    static final ValueKey<Long> POWER = ValueKey.of("dungeon.blessing_power", Long.class);

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource time;
    private DragonBook book;
    private RunClock run = new RunClock();
    private Subscription probe;
    private Phase phase;
    private boolean ended;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        book = new DragonBook(context.service(Trackers.class).tracker(context.featureId()));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("dungeons.tick_timers", 10).name("M7 dragons")
                .placement(Placement.below(Id.of("dungeons.tick_timers"), 4)).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(DragonCard::render).orElse(Element.EMPTY))
                .preview(CARD, DragonCard.preview()).build()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.NECRON.cue(), m -> enter(true)));
        context.own(chat.on(context.featureId(), DragonPatterns.ADMITTED, m -> {
            if (phase == null) return;
            phase.board.admitted(phase.now());
            phase.flush();
        }));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> {
            ended = true;
            stop();
        }));
        context.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        ProfileSwitch.on(context, this::reset);
        context.on(SidebarChanged.class, e -> sidebar());
        context.on(ConnectionSample.class, e -> clock.accept(e, time.millis()));
        context.on(ServerHeartbeat.class, e -> clock.accept(e, time.millis()));
        context.on(ParticleSent.class, p -> {
            if (p.count() != 20 || phase == null || !phase.packets || !DragonSpawn.isSpawn(p)) return;
            var k = DragonKind.atParticle(Math.rint(p.position().x()), Math.rint(p.position().z()));
            if (k != null) phase.spawn(k, DragonSpawn.high(p));
        });
        context.on(BlockChanged.class, e -> {
            if (phase != null && "minecraft:air".equals(e.to())
                    && phase.board.statue(e.position(), phase.now())) {
                phase.redraw = true;
                phase.flush();
            }
        });
        context.on(BodyDeath.class, e -> {
            if (phase != null && e.confirmed() && DragonBoard.TYPE.equals(e.type())) {
                phase.board.confirmed(e.id(), phase.now());
                phase.flush();
            }
        });
        context.own(values.observe(POWER, v -> configure()));
        context.own(values.observe(TIME, v -> configure()));
        context.own(values.observe(Teammates.MY_CLASS, v -> configure()));
        for (var key : List.of(ORDER, TOGETHER, SIDE, HEALER_SIDE, SPLIT_TICKS, SPLIT_POWER, SPLIT_PURPLE, HUD, BOXES,
                UNIT, TIMERS, HEALTH_LABELS, GUIDE_LINE)) {
            context.own(settings.onChange(key, v -> configure()));
        }
        context.own((Subscription) this::reset);
        sidebar();
    }

    private void reset() {
        stop();
        run = new RunClock();
        ended = false;
    }

    private void stop() {
        if (probe != null) probe.close();
        probe = null;
        var old = phase;
        phase = null;
        if (old != null) old.close();
    }

    private void sidebar() {
        if (run.update(DungeonText.lines(context.service(SkyblockState.class).sidebar()))) {
            stop();
            ended = false;
        }
        if (!ended && "M7".equals(run.floor()) && probe == null && phase == null) {
            probe = context.scheduler().every(20, () -> {
                var p = context.service(PlayerPosition.class).feet().orElse(null);
                if (p != null && p.y() < 45 && p.x() >= 0 && p.x() <= 115 && p.z() >= 40 && p.z() <= 140) enter(false);
            });
        }
    }

    /** @param whole seen from its first moment, so broken statues are all counted */
    private void enter(boolean whole) {
        if (ended || phase != null || !"M7".equals(run.floor())) return;
        stop();
        phase = new Phase(whole);
        phase.start();
        configure();
        phase.refresh();
    }

    private void configure() {
        if (phase == null) return;
        String side = settings.get(SIDE);
        if ("auto".equals(side)) {
            side = switch (values.get(Teammates.MY_CLASS).orElse("")) {
                case "mage", "berserk" -> "first";
                case "archer", "tank" -> "second";
                case "healer" -> settings.get(HEALER_SIDE);
                default -> "none";
            };
        }
        phase.choice = new DragonBoard.Choice(DragonKind.order(settings.get(TOGETHER), DragonKind.TOGETHER),
                DragonKind.order(settings.get(ORDER), DragonKind.SPLIT), side, settings.get(SPLIT_TICKS),
                settings.get(SPLIT_POWER), settings.get(SPLIT_PURPLE));
        phase.power = values.get(POWER)
                .map(p -> OptionalDouble.of(p + (values.get(TIME).orElse(0L) > 0 ? TIME_POWER : 0)))
                .orElse(OptionalDouble.empty());
        phase.redraw = true;
    }

    /** Runs before the phase does, so its first tick already has a count to start from. */
    private final TickClock clock = new TickClock();

    private final class Phase implements Subscription {
        final List<Subscription> resources = new ArrayList<>();
        final DragonBoard board = new DragonBoard();
        final long anchor = time.millis();
        final Mobs mobs = context.service(Mobs.class);
        final ValuePublisher<String> priority = own(values.publish(PRIORITY));
        final ValuePublisher<Long> priorityTicks = own(values.publish(PRIORITY_TICKS));
        final ValuePublisher<Long> priorityHealth = own(values.publish(PRIORITY_HEALTH));
        final ValuePublisher<Long> alive = own(values.publish(ALIVE));
        final ValuePublisher<Long> spawning = own(values.publish(SPAWNING));
        final ValuePublisher<Long> done = own(values.publish(DONE));
        final ValuePublisher<String> last = own(values.publish(LAST));
        final ValuePublisher<Double> lastSeconds = own(values.publish(LAST_SECONDS));
        final ValuePublisher<Double> best = own(values.publish(BEST));
        final ValuePublisher<DragonCard> card = own(values.publish(CARD));
        final WorldShapes.Handle marks = own(context.service(WorldShapes.class).add(List.of()));
        final boolean whole;
        DragonBoard.Choice choice;
        OptionalDouble power = OptionalDouble.empty();
        Subscription ice, tint;
        boolean packets, redraw, danger;
        Vec3 feet;
        DragonKind target;
        DragonBoard.Priority pick;
        long previousTicks = -1;
        final long[] displayed = new long[5];
        final Shape.Label[] labels = new Shape.Label[5];
        final Box[] positions = new Box[5];

        Phase(boolean whole) { this.whole = whole; }

        <T extends Subscription> T own(T resource) {
            resources.add(resource);
            return resource;
        }

        void start() {
            var particles = context.service(Particles.class);
            packets = particles.sentAvailable();
            if (packets) own(particles.watchSent(Set.of(DragonSpawn.FLAME)));
            own(mobs.need());
            own(mobs.watchBodies(Set.of(DragonBoard.TYPE)));
            var blocks = context.service(BlockChanges.class);
            if (blocks.available()) own(blocks.watch(Set.of("minecraft:air")));
            tint();
            own(settings.onChange(HIDE_TINT, v -> tint()));
            own(context.scheduler().every(2, this::refresh));
        }

        @Override public void close() {
            for (var resource : resources.reversed()) resource.close();
            if (ice != null) ice.close();
            if (tint != null) tint.close();
        }

        void tint() {
            if (tint != null) tint.close();
            tint = settings.get(HIDE_TINT) ? context.service(RenderLimits.class).hideDragonTint() : null;
        }

        /** Ice Spray puts packed ice on stands around the dragon. Read only while a dragon could still get it. */
        void spray() {
            boolean open = false;
            for (var k : DragonKind.ALL) open |= sprayable(board.get(k));
            if (!open || !settings.get(SPRAY)) {
                if (ice != null) ice.close();
                ice = null;
                return;
            }
            if (ice == null) {
                ice = mobs.watchBlocks(Set.of(ICE));
                return;
            }
            for (var block : mobs.blocks()) {
                if (block.holder() != BlockSeen.Holder.WORN || !ICE.equals(block.block())) continue;
                for (var k : DragonKind.ALL) {
                    var s = board.get(k);
                    if (!sprayable(s)) continue;
                    var c = s.box.center();
                    if (new Vec3(c.x(), s.box.min().y(), c.z()).distanceTo(block.position()) > 8) continue;
                    s.sprayed = redraw = true;
                    triggers.fire(Id.of("dungeon.dragon_sprayed"), Map.of("dragon", k.id));
                }
            }
        }

        static boolean sprayable(DragonBoard.Slot s) {
            return s.state == DragonBoard.State.ALIVE && s.box != null && !s.sprayed;
        }

        double now() { return clock.since(anchor, time.millis()).ticks(); }

        void spawn(DragonKind k, boolean high) {
            double now = now();
            if (board.spawn(k, now) == null) return;
            board.get(k).high = high;
            drain();
            redraw = true;
            update(now);
        }

        void refresh() {
            double now = now();
            int before = board.order.size();
            board.tick(now);
            board.bodies(mobs.bodies(), now);
            redraw |= before != board.order.size();
            spray();
            drain();
            update(now);
        }

        void flush() {
            if (!redraw && board.changes.isEmpty() && board.verdicts.isEmpty()) return;
            drain();
            update(now());
        }

        void drain() {
            while (!board.changes.isEmpty()) {
                var change = board.changes.remove();
                redraw = true;
                if (change.state() == DragonBoard.State.ALIVE) {
                    triggers.fire(Id.of("dungeon.dragon_spawned"), Map.of("dragon", change.kind().id));
                } else killed(change);
            }
            while (!board.verdicts.isEmpty()) {
                var verdict = board.verdicts.remove();
                redraw = true;
                if (whole) done.set((long) board.done());
                triggers.fire(Id.of(verdict.counted() ? "dungeon.dragon_counted" : "dungeon.dragon_missed"),
                        Map.of("dragon", verdict.kind().id));
                if (!verdict.counted() && settings.get(MISSED_LINE)) {
                    alerts.urgent(verdict.kind().label + " missed its statue, it spawns again", 4);
                }
            }
        }

        void killed(DragonBoard.Change change) {
            var k = change.kind();
            double seconds = change.seconds();
            var result = book.record(k, seconds);
            if (seconds >= 1 && seconds <= 300) {
                last.set(k.id);
                lastSeconds.set(seconds);
                best.set(result.best());
                if (settings.get(KILL_LINE)) {
                    alerts.asked(k.label + " " + DragonCard.timer(Math.round(seconds * 10), false)
                            + " · best " + DragonCard.timer(Math.round(result.best() * 10), false), 3);
                }
            }
            triggers.fire(Id.of("dungeon.dragon_killed"), Map.of("dragon", k.id, "real", change.real(),
                    "seconds", seconds, "best", result.best(), "new_best", result.improved()));
        }

        void title(String text) {
            alerts.title(text, 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
        }

        void announce(double now, DragonBoard.Priority pick) {
            boolean warning = board.danger();
            if (warning && !danger) {
                triggers.fire(Id.of("dungeon.dragons_danger"), Map.of("alive", 4L));
                if (settings.get(DANGER)) title("Fifth dragon in 5s");
            }
            danger = warning;
            // Let both packets arrive before deciding which title and rule fields to send.
            for (var k : DragonKind.ALL) {
                var s = board.get(k);
                if (s.state != DragonBoard.State.SPAWNING || s.announced
                        || now <= s.spawnAt - DragonBoard.DELAY + choice.splitTicks()) continue;
                s.announced = true;
                boolean mine = pick.kind() == k;
                triggers.fire(Id.of("dungeon.dragon_spawning"), Map.of("dragon", k.id,
                        "priority", mine, "split", pick.split()));
                if (mine && settings.get(TITLE) && !(warning && settings.get(DANGER))) title(k.label + " spawning");
            }
        }

        void update(double now) {
            if (redraw) pick = board.priority(choice, power);

            target = pick.kind();
            boolean ticks = "ticks".equals(settings.get(UNIT));
            if (redraw) Arrays.fill(labels, null);
            boolean shapes = redraw;
            boolean rows = redraw;
            boolean guiding = false;
            long remaining = -1;
            for (var k : DragonKind.ALL) {
                int i = k.ordinal();
                var s = board.get(k);
                boolean timer = s.state == DragonBoard.State.SPAWNING;
                long value = timer ? s.remaining(now) : s.health;
                if (timer && k == target) {
                    remaining = value;
                    guiding = settings.get(GUIDE_LINE);
                }
                if (timer && !ticks) value = (value + 1) / 2;
                if (displayed[i] != value) {
                    displayed[i] = value;
                    labels[i] = null;
                    rows = true;
                    shapes |= settings.get(timer ? TIMERS : HEALTH_LABELS);
                }
                if (settings.get(HEALTH_LABELS) && !Objects.equals(positions[i], s.box)) {
                    positions[i] = s.box;
                    labels[i] = null;
                    shapes = true;
                }
            }
            if (remaining != previousTicks || redraw) {
                previousTicks = remaining;
                if (remaining < 0) priorityTicks.clear();
                else priorityTicks.set(remaining);
            }
            if (rows) {
                alive.set((long) board.count(DragonBoard.State.ALIVE));
                spawning.set((long) board.count(DragonBoard.State.SPAWNING));
                if (target == null) priority.clear();
                else priority.set(target.id);
                if (target == null || board.get(target).health <= 0) priorityHealth.clear();
                else priorityHealth.set(board.get(target).health);
                var next = settings.get(HUD) ? DragonCard.read(board, target, now, ticks, whole) : null;
                if (next == null) card.clear();
                else card.set(next);
            }
            var next = guiding ? context.service(PlayerPosition.class).feet().orElse(null) : null;
            if (feet == null ? next != null : next == null || feet.distanceTo(next) >= .25) {
                feet = next;
                shapes = true;
            }
            if (shapes) draw(ticks);
            redraw = false;
            announce(now, pick);
        }

        void draw(boolean ticks) {
            var shapes = new ArrayList<Shape>();
            for (var k : board.order) {
                var slot = board.get(k);
                int color = 0xFF000000 | k.rgb;
                if (settings.get(BOXES)) {
                    shapes.add(new Shape.Outline(k.box, 0xC0000000 | k.rgb, false, false));
                    if (k == target) shapes.add(new Shape.Outline(k.box, 0x30000000 | k.rgb, true, false));
                }
                int i = k.ordinal();
                if (labels[i] == null && slot.state == DragonBoard.State.SPAWNING && settings.get(TIMERS)) {
                    labels[i] = new Shape.Label(slot.high
                            ? k.spawn.add(0, DragonSpawn.HIGH - DragonSpawn.LOW, 0) : k.spawn, DragonCard.timer(displayed[i], ticks), color, true, false);
                }
                if (labels[i] == null && settings.get(HEALTH_LABELS) && slot.health > 0) {
                    var center = slot.box.center();
                    var above = new Vec3(center.x(), slot.box.max().y() + 1, center.z());
                    labels[i] = new Shape.Label(above, MilestoneCard.number(slot.health), color, true, false);
                }
                if (labels[i] != null) shapes.add(labels[i]);
            }
            if (feet != null) shapes.add(new Shape.Line(feet.add(0, 1.62, 0), target.spawn, 0xFF000000 | target.rgb, false));
            marks.set(shapes);
        }
    }
}
