package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "mining.precision_target", islands = {"mining_1", "gold_mine", "mining_2", "deep_caverns",
        "mining_3", "dwarven_mines", "crystal_hollows", "mineshaft", "glacite_mineshafts",
        "combat_1", "spiders_den", "combat_3", "the_end", "crimson_isle"})
public final class PrecisionTarget implements Feature {
    private static final String ID = "mining.precision_target";
    private static final Set<String> TOOLS = Set.of("PICKAXE", "DRILL", "GAUNTLET");
    public static final Setting<Boolean> TOOL_ONLY = Setting.toggle(ID + ".tool_only", true);
    public static final Setting<Long> HOLD = Setting.wholeNumber(ID + ".hold_ms", 400, 100, 1500);
    public static final Setting<Long> SIZE = Setting.wholeNumber(ID + ".size", 30, 10, 80);
    public static final Setting<Boolean> FACE = Setting.toggle(ID + ".face", true);
    public static final Setting<Long> OPACITY = Setting.wholeNumber(ID + ".opacity", 70, 20, 100);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", false);
    public static final Setting<Boolean> RESET = Setting.toggle(ID + ".reset_uptime", false).more();

    public static final ValueKey<Boolean> LIVE = ValueKey.of("mining.precision_live", Boolean.class);
    public static final ValueKey<Boolean> ON_TARGET = ValueKey.of("mining.precision_on_target", Boolean.class);
    public static final ValueKey<String> SIDE = ValueKey.of("mining.precision_face", String.class);
    public static final ValueKey<Long> BLOCK = ValueKey.of("mining.precision_block_uptime", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("mining.precision_uptime", Long.class);
    public static final ValueKey<String> PERK = ValueKey.of("mining.precision_perk", String.class);
    static final ValueKey<PrecisionCard> CARD = ValueKey.of(ID + "_card", PrecisionCard.class);

    private final PrecisionSpot spot = new PrecisionSpot();
    private final PrecisionUptime block = new PrecisionUptime();
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<PrecisionUptime> SESSIONS = new AcrossWarps<>(PrecisionUptime::new);
    private PrecisionUptime session = new PrecisionUptime();
    private Values values;
    private Settings settings;
    private PlayerPosition player;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private Triggers triggers;
    private ValuePublisher<Boolean> live, aimed;
    private ValuePublisher<String> side, perk;
    private ValuePublisher<Long> current, total;
    private ValuePublisher<PrecisionCard> card;
    private TargetBlock target;
    private boolean everAimed, idleTick;
    private long sampled, aimedMillis;

    @Override
    public void activate(FeatureContext context) {
        var particles = context.service(Particles.class);
        player = context.service(PlayerPosition.class);
        if (!particles.available() || !player.targetAvailable()) return;
        context.own(particles.watch(PrecisionSpot.TYPES));
        values = context.service(Values.class);
        session = SESSIONS.of(values);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        live = context.own(values.publish(LIVE));
        aimed = context.own(values.publish(ON_TARGET));
        side = context.own(values.publish(SIDE));
        perk = context.own(values.publish(PERK));
        current = context.own(values.publish(BLOCK));
        total = context.own(values.publish(SESSION));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("hud." + ID)
                .hiddenByDefault().show(Show.WHEN_ACTIVE).activity(CARD).rows(2)
                .placement(Placement.below(Id.of("mining.breakpoints"), 4))
                .content(r -> r.get(CARD).map(PrecisionCard::render).orElse(Element.EMPTY))
                .preview(CARD, PrecisionCard.PREVIEW).build()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> poll(clock.millis())));
        context.own(values.observe(Hotm.TREE, ignored -> updatePerk()));
        for (var setting : List.of(TOOL_ONLY, HOLD, SIZE, FACE, OPACITY, HUD, RESET)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        configure();
        context.on(ParticleSeen.class, this::particle);
        context.scheduler().every(1, () -> {
            idleTick = spot.position() == null && !idleTick;
            if (!idleTick) poll(clock.millis());
        });
    }

    private void configure() {
        spot.hold(settings.get(HOLD));
        poll(clock.millis());
        if (settings.get(RESET)) {
            session.reset();
            total.clear();
            settings.set(RESET, false);
        }
        if (spot.position() != null) {
            draw();
            percentages();
        }
    }

    private boolean onTarget() {
        return spot.state() == PrecisionSpot.State.AIMED;
    }

    private TargetBlock readTarget() {
        boolean tool = !settings.get(TOOL_ONLY) || values.get(SkyblockValues.HELD_ITEM)
                .filter(item -> TOOLS.contains(item.type())).isPresent();
        return tool && player.targetAvailable() ? player.target().orElse(null) : null;
    }

    private void poll(long now) {
        sample(now, readTarget());
    }

    private void sample(long now, TargetBlock next) {
        if (spot.position() != null) {
            // Split samples at particle changes and never count a gap after expiry.
            long elapsed = Math.max(0, Math.min(now, spot.deadline()) - sampled);
            sampled += elapsed;
            block.sample(elapsed, onTarget());
            session.sample(elapsed, onTarget());
            if (onTarget()) aimedMillis += elapsed;
            if (!spot.live(now)) {
                if (everAimed) triggers.fire(Id.of("mining.precision_lost"),
                        Map.of("block", target.block(), "seconds_on", aimedMillis / 1000.0));
                hide();
            }
            percentages();
        }
        if (!Objects.equals(target, next)) {
            hide();
            block.reset();
            target = next;
        }
    }

    private void particle(ParticleSeen event) {
        if (!PrecisionSpot.TYPES.contains(event.type())) return;
        TargetBlock next = readTarget();
        if (Objects.equals(next, target) && (next == null || !PrecisionSpot.near(event.position(), next.position()))) {
            return;
        }
        sample(event.atMillis(), next);
        Vec3 previous = spot.position();
        boolean before = onTarget();
        if (target == null || !spot.offer(event.type(), event.position(), target.position(), event.atMillis())) return;
        if (!event.position().equals(previous)) {
            everAimed = false;
            aimedMillis = 0;
            sampled = event.atMillis();
        } else if (before == onTarget()) return;
        draw();
        publish(LIVE, live, true);
        publish(ON_TARGET, aimed, onTarget());
        publish(SIDE, side, spot.face());
        updatePerk();
        percentages();
        if (onTarget() && !everAimed) {
            everAimed = true;
            triggers.fire(Id.of("mining.precision_on_target"), Map.of("block", target.block()));
        }
    }

    private void updatePerk() {
        if (spot.position() == null) return;
        int level = SpeedReading.perk(values.get(Hotm.TREE), "Precision Mining", true);
        publish(PERK, perk, level < 0 ? "unknown" : level == 0 ? "off" : "enabled");
    }

    private void percentages() {
        Long all = session.percent().orElse(null);
        publish(SESSION, total, all);
        if (spot.position() == null) return;
        Long here = block.percent().orElse(null);
        publish(BLOCK, current, here);
        publish(CARD, card, settings.get(HUD) ? new PrecisionCard(onTarget(), here, all) : null);
    }

    private <T> void publish(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return;
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void draw() {
        int alpha = (int) Math.round(settings.get(OPACITY) * 255.0 / 100);
        int color = (alpha << 24) | SpreadMap.rgb(onTarget() ? Tone.SUCCESS : Tone.ACCENT);
        var box = new Box(spot.position(), spot.position()).grow(settings.get(SIZE) / 200.0);
        var marker = new Shape.Outline(box, color, true, false);
        shapes.set(settings.get(FACE) ? List.of(marker, new Shape.Outline(spot.surface(), color, false, false))
                : List.of(marker));
    }

    private void hide() {
        if (spot.position() == null) return;
        spot.clear();
        shapes.set(List.of());
        live.clear();
        aimed.clear();
        side.clear();
        perk.clear();
        current.clear();
        card.clear();
    }

    private void reset() {
        hide();
        target = null;
        block.reset();
        session.reset();
        total.clear();
    }
}
