package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.api.skyblock.ComboBar.GeckoPatterns.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.rift_gecko", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftGecko implements Feature {
    private static final String PREFIX = "world.rift_gecko.";
    public static final Setting<Boolean> CARD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> CUE = Setting.toggle(PREFIX + "combo_cue", true);
    public static final Setting<Long> WARN = Setting.wholeNumber(PREFIX + "warn_at", 3, 1, 6);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true).onlyIf(CUE);
    public static final Setting<Boolean> DEADLINE = Setting.toggle(PREFIX + "deadline", true);
    public static final Setting<Boolean> FAKES = Setting.toggle(PREFIX + "mark_fakes", true);
    public static final Setting<Boolean> REAL = Setting.toggle(PREFIX + "mark_real", false);

    static final ValueKey<Long> COMBO = ValueKey.of("world.gecko_combo", Long.class);
    static final ValueKey<Long> HITS = ValueKey.of("world.gecko_hits_left", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("world.gecko_combo_left", Long.class);
    static final ValueKey<Long> HEALTH = ValueKey.of("world.gecko_health", Long.class);
    static final ValueKey<Long> MAX = ValueKey.of("world.gecko_health_max", Long.class);
    static final ValueKey<Long> MODS = ValueKey.of("world.gecko_modifiers", Long.class);
    static final ValueKey<Long> SECONDS = ValueKey.of("world.gecko_deadline", Long.class);
    static final Id LOW = Id.of("world.gecko_combo_low"), UP = Id.of("world.gecko_combo_up"),
            LOST = Id.of("world.gecko_combo_lost"), REVIVED = Id.of("world.gecko_revived");

    private static final class Memory {
        Set<GeckoModifiers> mods;
        boolean revival;
    }
    private static final AcrossWarps<Map<String, Memory>> MEMORY = new AcrossWarps<>(HashMap::new);

    private Values values;
    private SkyblockState state;
    private InstantSource clock;
    private Alerts alerts;
    private Settings settings;
    private InventoryQuery inventory;
    private Triggers triggers;
    private Mobs mobs;
    private Subscription need, watch;
    private WorldShapes.Handle shapes;
    private List<Shape> shown = List.of();
    private final Set<Integer> targets = new HashSet<>();
    private final List<Shape> real = new ArrayList<>(), fake = new ArrayList<>();
    private final TextMemo<Boolean> names = new TextMemo<>(line -> state.compiled(MOB).matcher(line).matches());
    private final Map<ValueKey<Long>, ValuePublisher<Long>> outputs = new HashMap<>();
    private ValuePublisher<GeckoCard> card;
    private GeckoCard last, displayed;
    private Memory memory;
    private GeckoModifiers.Block block;
    private GeckoFight fight;
    private boolean chatWins, announced;
    private int deadline;

    @Override
    public void activate(FeatureContext c) {
        values = c.service(Values.class);
        state = c.service(SkyblockState.class);
        clock = c.service(InstantSource.class);
        settings = c.service(Settings.class);
        alerts = c.service(Alerts.class);
        inventory = c.service(InventoryQuery.class);
        triggers = c.service(Triggers.class);
        mobs = c.service(Mobs.class);
        shapes = c.own(c.service(WorldShapes.class).add(List.of()));
        c.own(c.service(Hud.class).add(GeckoCard.widget()));
        card = c.own(values.publish(GeckoCard.KEY));
        for (var key : List.of(COMBO, HITS, LEFT, HEALTH, MAX, MODS, SECONDS))
            outputs.put(key, c.own(values.publish(key)));
        c.own(this::release);
        for (var key : List.of(SkyblockValues.AREA, SkyblockValues.PROFILE_ID, SkyblockValues.SERVER))
            c.own(values.observe(key, ignored -> configure()));
        c.own(settings.onChange(CARD, ignored -> publish()));
        for (var setting : List.of(REAL, FAKES)) c.own(settings.onChange(setting, ignored -> draw()));
        c.on(MenuChanged.class, e -> {
            if (need == null || chatWins || e.menu().isEmpty()) return;
            var menu = e.menu().get();
            if (!menu.items().isEmpty() && state.compiled(MENU).matcher(menu.title()).matches())
                remember(GeckoModifiers.menu(menu), false);
        });
        c.on(ChatReceived.class, e -> {
            if (need != null) remember(block.read(state, e.text(), clock.millis()), true);
        });
        c.on(SidebarChanged.class, e -> {
            if (need != null) sidebar(GeckoPatterns.deadline(state, e.sidebar().lines()));
        });
        c.on(ComboBar.class, this::combo);
        c.on(MobsUpdated.class, ignored -> scan());
        c.on(EntityAttacked.class, e -> {
            if (fight != null && targets.contains(e.id())) {
                fight.participant = true;
                publish();
            }
        });
        c.scheduler().every(5, () -> {
            if (need != null) expire(clock.millis());
        });
        configure();
    }

    private void release() {
        if (need != null) {
            watch.close();
            need.close();
            need = null;
        }
        fight = null;
        targets.clear();
        names.clear();
        real.clear();
        fake.clear();
    }

    private void configure() {
        release();
        draw();
        publish();
        if (!values.get(SkyblockValues.AREA).orElse("").equals("Time Chamber")) return;
        memory = MEMORY.of(values).computeIfAbsent(values.get(SkyblockValues.PROFILE_ID).orElse(""),
                ignored -> new Memory());
        block = new GeckoModifiers.Block();
        chatWins = announced = false;
        deadline = -1;
        need = mobs.need();
        watch = mobs.watchBodies(Set.of("minecraft:player"));
    }

    private void remember(Set<GeckoModifiers> mods, boolean chat) {
        if (mods == null) return;
        chatWins = chat;
        memory.mods = mods;
        memory.revival = mods.contains(GeckoModifiers.REVIVAL);
        publish();
    }

    private void sidebar(int seconds) {
        if (seconds == deadline) return;
        if (!announced && seconds >= 0 && seconds <= 30 && deadline > 30 && fight != null) {
            announced = true;
            if (settings.get(DEADLINE)) alerts.urgent("Damage grows in 30s", 3);
        }
        deadline = seconds;
        publish();
    }

    private void expire(long now) {
        remember(block.expire(now), true);
        if (fight == null || now - fight.lastSeen < 5000) return;
        fight = null;
        chatWins = false;
        deadline = -1;
        targets.clear();
        fake.clear();
        real.clear();
        draw();
        publish();
    }

    private void combo(ComboBar bar) {
        if (need == null) return;
        long now = clock.millis();
        expire(now);
        if (fight == null) {
            if (bar.filled() == 0 || (bar.multiplier() == 1 && bar.green() == 0)) return;
            fight = new GeckoFight();
        }
        int before = fight.combo();
        boolean low = fight.bar(bar, settings.get(WARN), now);
        publish();
        int current = bar.multiplier();
        if (before > 0 && current > before) triggers.fire(UP, Map.of("combo", (long) current));
        if (before > current) triggers.fire(LOST, Map.of("combo", (long) before));
        if (!low) return;
        triggers.fire(LOW, Map.of("combo", (long) current));
        if (!settings.get(CUE)) return;
        boolean knife = inventory.contains(item -> item.id().equals("TIME_KNIFE"));
        alerts.title((knife ? "Throw a shuriken" : "Hit now") + " · ×" + current, .8);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
    }

    private void scan() {
        if (need == null) return;
        long now = clock.millis();
        expire(now);
        names.begin(state.compiled(MOB));
        targets.clear();
        fake.clear();
        real.clear();
        Mob boss = null;
        for (var mob : mobs.nearby()) {
            boolean gecko = names.get(mob.name());
            boolean clone = gecko && mob.name().contains("?");
            for (String line : mob.lines()) {
                if (!names.get(line)) continue;
                gecko = true;
                clone |= line.contains("?");
            }
            if (!gecko) continue;
            targets.add(mob.id());
            if (!clone && boss == null) boss = mob;
            if (mob.box().isPresent()) (clone ? fake : real).add(new Shape.Outline(mob.box().get(),
                    clone ? 0xFFFF5252 : 0xFF55EA80, false, false));
        }
        draw();
        if (boss == null) return;
        if (fight == null) fight = new GeckoFight();
        long hp = boss.health().isPresent() ? boss.health().getAsLong() : bodyHealth(boss.id());
        boolean revived = fight.boss(boss.id(), hp, now);
        if (revived) {
            memory.revival = true;
            if (memory.mods != null && !memory.mods.contains(GeckoModifiers.REVIVAL)) {
                var learned = EnumSet.of(GeckoModifiers.REVIVAL);
                learned.addAll(memory.mods);
                memory.mods = Set.copyOf(learned);
            }
        }
        publish();
        if (revived) triggers.fire(REVIVED, Map.of());
    }

    private long bodyHealth(int id) {
        for (var body : mobs.bodies())
            if (body.id() == id && body.type().equals("minecraft:player") && body.health().isPresent())
                return Math.round(body.health().getAsDouble());
        return -1;
    }

    private void draw() {
        var marks = new ArrayList<Shape>();
        if (settings.get(FAKES)) marks.addAll(fake);
        if (settings.get(REAL)) marks.addAll(real);
        if (!shown.equals(marks)) {
            shown = List.copyOf(marks);
            // Only a "?" in the name tells a copy, so it gets the word.
            shapes.set(shown, settings.get(FAKES) ? fake.stream().map(copy -> Shape.Label.over(((Shape.Outline) copy).box(),
                    "Copy", 0xFFFF5252)).toList() : List.of());
        }
    }

    private void update(ValueKey<Long> key, long value) {
        if (values.get(key).orElse(-1L) == value) return;
        if (value < 0) outputs.get(key).clear();
        else outputs.get(key).set(value);
    }

    private void publish() {
        if (fight == null) {
            if (last != null) {
                outputs.values().forEach(ValuePublisher::clear);
                if (displayed != null) card.clear();
                displayed = null;
                last = null;
            }
            return;
        }
        var mods = memory.mods;
        var known = mods == null && memory.revival ? Set.of(GeckoModifiers.REVIVAL) : mods;
        var next = new GeckoCard(fight.combo(), fight.hits(mods, deadline), fight.filled(), fight.percent(),
                fight.remaining(known), fight.maximum(known), mods == null ? -1 : mods.size(), deadline);
        if (!next.equals(last)) {
            last = next;
            update(COMBO, next.combo());
            update(HITS, next.hits());
            update(LEFT, next.percent());
            update(HEALTH, next.health());
            update(MAX, next.health() < 0 ? -1 : next.max());
            update(MODS, next.mods());
            update(SECONDS, deadline);
        }
        GeckoCard visible = fight.participant && settings.get(CARD) ? next : null;
        if (!Objects.equals(displayed, visible)) {
            displayed = visible;
            if (visible == null) card.clear();
            else card.set(visible);
        }
    }
}
