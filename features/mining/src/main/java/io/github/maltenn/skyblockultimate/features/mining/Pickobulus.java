package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "mining.pickobulus", islands = {"mining_1", "gold_mine", "mining_2", "deep_caverns",
        "mining_3", "dwarven_mines", "crystal_hollows", "mineshaft", "glacite_mineshafts"})
public final class Pickobulus implements Feature {
    private static final String ID = "mining.pickobulus";
    public static final Setting<Boolean> OUTLINE = Setting.toggle(ID + ".outline", true);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> ON_COOLDOWN = Setting.choice(ID + ".on_cooldown", "dim", "dim", "hide", "show");
    public static final Setting<Long> OPACITY = Setting.wholeNumber(ID + ".opacity", 80, 20, 100).onlyIf(OUTLINE);
    public static final Setting<Long> MAX_BOXES = Setting.wholeNumber(ID + ".max_boxes", 120, 20, 216).onlyIf(OUTLINE);
    public static final Setting<Boolean> MATERIALS = Setting.toggle(ID + ".materials", true).onlyIf(HUD);

    public static final ValueKey<Long> BLOCKS = ValueKey.of(ID + "_blocks", Long.class);
    public static final ValueKey<Boolean> READY = ValueKey.of(ID + "_ready", Boolean.class);
    public static final ValueKey<String> TOP = ValueKey.of(ID + "_top", String.class);
    public static final ValueKey<Long> LAST_PREDICTED = ValueKey.of(ID + "_last_predicted", Long.class);
    public static final ValueKey<Long> LAST_ACTUAL = ValueKey.of(ID + "_last_actual", Long.class);
    static final ValueKey<PickobulusCard> CARD = ValueKey.of(ID + "_card", PickobulusCard.class);

    private Values values;
    private Settings settings;
    private VisibleBlocks world;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> blocks, predicted, actual;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<String> top;
    private ValuePublisher<PickobulusCard> card;
    private final Deque<PickobulusCard.Pair> history = new ArrayDeque<>();
    private long pending = -1, deadline, tick, nextRead, seconds;
    private boolean held, shown;
    private TargetBlock aim;
    private BlockCube cube;
    private PickobulusModel.Estimate estimate;
    private Map<String, Integer> weights;
    private List<Vec3> drawn = List.of();
    private int color;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        world = context.service(VisibleBlocks.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        blocks = context.own(values.publish(BLOCKS));
        ready = context.own(values.publish(READY));
        top = context.own(values.publish(TOP));
        predicted = context.own(values.publish(LAST_PREDICTED));
        actual = context.own(values.publish(LAST_ACTUAL));
        card = context.own(values.publish(CARD));
        context.own((Subscription) this::reset);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("hud." + ID)
                .show(Show.WHEN_ACTIVE).activity(CARD).rows(2)
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 320))
                .content(r -> r.get(CARD).map(PickobulusCard::render).orElse(Element.EMPTY))
                .preview(CARD, PickobulusCard.PREVIEW).build()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> stop()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> calculate()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> held()));
        for (Setting<?> setting : List.of(OUTLINE, HUD, ON_COOLDOWN, OPACITY, MAX_BOXES, MATERIALS)) {
            context.own(settings.onChange(setting, ignored -> draw()));
        }
        context.own(settings.onChange(Mineshafts.WEIGHTS, text -> {
            weights = PityModel.parseWeights(settings.get(Mineshafts.WEIGHTS));
            calculate();
        }));
        weights = PityModel.parseWeights(settings.get(Mineshafts.WEIGHTS));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), PickaxeAbility.USED, match -> {
            if ("Pickobulus".equals(match.group("ability"))) {
                pending = shown ? estimate.blocks() : -1;
                deadline = clock.millis() + 5000;
            }
        }));
        context.own(chat.on(context.featureId(), FlowstatePatterns.RESULT, match -> {
            String digits = match.group("count").replace(",", "").replace(".", "");
            if (digits.length() <= 18) result(Long.parseLong(digits));
        }));
        context.own(chat.on(context.featureId(), PickobulusPatterns.NONE, ignored -> result(0)));
        held();
        context.scheduler().every(1, this::update);
    }

    private void held() {
        held = values.get(SkyblockValues.HELD_ITEM).map(item ->
                item.lore().stream().anyMatch(PickobulusPatterns::matches)).orElse(false);
        if (!held) stop();
    }

    private void update() {
        tick++;
        if (!world.available()) {
            if (aim != null || !history.isEmpty() || pending >= 0) reset();
            return;
        }
        if (!held) return;
        // Sample on tick so the ability's chat listener cannot hide the prediction before USED.
        long left = "Pickobulus".equals(values.get(PickaxeAbility.ABILITY).orElse(null))
                ? values.get(PickaxeAbility.LEFT).orElse(0L) : 0;
        boolean changed = left != seconds;
        seconds = left;
        var next = world.aimed(PickobulusModel.RAISE, PickobulusModel.REACH).orElse(null);
        if (next == null || !world.available()) {
            stop();
            return;
        }
        if (next.equals(aim)) {
            if (changed) draw();
            return;
        }
        if (tick < nextRead) {
            stop();
            return;
        }
        nextRead = tick + 2;
        aim = next;
        cube = world.cube(next.position(), PickobulusModel.LOW, PickobulusModel.HIGH).orElse(null);
        if (cube == null || !world.available()) stop();
        else calculate();
    }

    private void calculate() {
        if (cube == null) return;
        estimate = PickobulusModel.at(values.get(SkyblockValues.ISLAND).orElse(""),
                values.get(SkyblockValues.AREA).orElse("")).estimate(cube, weights);
        draw();
    }

    private void result(long count) {
        if (pending < 0 || clock.millis() > deadline || !world.available()) return;
        if (history.size() == 20) history.removeFirst();
        history.addLast(new PickobulusCard.Pair(pending, count));
        publish(LAST_PREDICTED, predicted, pending);
        publish(LAST_ACTUAL, actual, count);
        pending = -1;
        draw();
    }

    private void draw() {
        if (estimate == null) return;
        String mode = settings.get(ON_COOLDOWN);
        boolean dim = seconds > 0 && mode.equals("dim");
        boolean hidden = seconds > 0 && mode.equals("hide");
        var positions = estimate.positions();
        int limit = Math.min(positions.size(), settings.get(MAX_BOXES).intValue());
        List<Vec3> marks = !hidden && settings.get(OUTLINE) ? positions.subList(0, limit) : List.of();
        int alpha = (int) Math.round(settings.get(OPACITY) * 255.0 / (dim ? 200 : 100));
        outline(marks, (alpha << 24) | SpreadMap.rgb(dim ? Tone.NEUTRAL : Tone.ACCENT));
        boolean hud = !hidden && settings.get(HUD);
        if (!hud && marks.isEmpty()) {
            clear();
            return;
        }
        shown = true;
        var materials = estimate.materials();
        publish(BLOCKS, blocks, estimate.blocks());
        publish(READY, ready, seconds == 0);
        publish(TOP, top, materials.isEmpty() ? null : materials.getFirst().name());
        publish(CARD, card, hud ? new PickobulusCard(estimate.blocks(),
                settings.get(MATERIALS) ? materials : List.of(), estimate.pity(), settings.get(MATERIALS) ? estimate.powder() : 0, dim ? seconds : 0,
                history.peekLast()) : null);
    }

    private void outline(List<Vec3> positions, int argb) {
        if (color == argb && drawn.equals(positions)) return;
        drawn = positions;
        color = argb;
        var marks = new ArrayList<Shape>();
        for (Vec3 p : positions) {
            marks.add(new Shape.Outline(new Box(p, p.add(1, 1, 1)).grow(-.01), argb, false, false));
        }
        shapes.set(List.copyOf(marks));
    }

    private <T> void publish(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return;
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void clear() {
        if (!shown) return;
        shown = false;
        blocks.clear();
        top.clear();
        ready.clear();
        card.clear();
    }

    private void stop() {
        aim = null;
        cube = null;
        estimate = null;
        if (!drawn.isEmpty()) outline(List.of(), 0);
        clear();
    }

    private void reset() {
        stop();
        pending = -1;
        history.clear();
        actual.clear();
        predicted.clear();
    }
}
