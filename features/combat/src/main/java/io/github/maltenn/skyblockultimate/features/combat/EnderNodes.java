package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.item.InventoryShifted;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.price.DraconicAltar;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

/** Display-only server particle outlines and profile loot in The End. */
@RegisterFeature(id = "combat.ender_nodes", islands = {"the_end", "combat_3"})
public final class EnderNodes implements Feature {
    private static final String PREFIX = "combat.ender_nodes.";
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> FILLED = Setting.toggle(PREFIX + "filled", false);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FFC77DFF");
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 32);
    public static final Setting<Long> HOLD = Setting.wholeNumber(PREFIX + "hold", 5, 2, 15);
    public static final Setting<Boolean> TRACKER = Setting.toggle(PREFIX + "tracker", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);

    public static final ValueKey<Long> NEAR = ValueKey.of("ender_nodes.near", Long.class);
    public static final ValueKey<Double> NEAREST = ValueKey.of("ender_nodes.nearest", Double.class);
    public static final ValueKey<Long> MINED = ValueKey.of("ender_nodes.mined", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("ender_nodes.mined_total", Long.class);
    public static final ValueKey<Double> PER_HOUR = ValueKey.of("ender_nodes.per_hour", Double.class);
    public static final ValueKey<Long> NESTS = ValueKey.of("ender_nodes.nests", Long.class);
    public static final ValueKey<String> DROPS = ValueKey.of("ender_nodes.drops", String.class);
    public static final ValueKey<Long> PROFIT = ValueKey.of("ender_nodes.profit", Long.class);
    public static final ValueKey<Long> PROFIT_PER_HOUR = ValueKey.of("ender_nodes.profit_per_hour", Long.class);
    public static final ValueKey<Boolean> UNPRICED = ValueKey.of("ender_nodes.unpriced", Boolean.class);
    public static final ValueKey<Boolean> NPC = ValueKey.of("ender_nodes.npc", Boolean.class);

    private static final Set<String> TYPES = Set.of(NodeWatch.PORTAL, NodeWatch.WITCH);
    private static final Set<String> BLOCKS = Set.of("minecraft:end_stone", "minecraft:obsidian");
    private final NodeWatch watch = new NodeWatch();
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private PlayerPosition player;
    private Particles particles;
    private BlockChanges changes;
    private WorldShapes.Handle shapes;
    private Subscription packets;
    private Subscription blocks;
    private ValuePublisher<Long> near;
    private ValuePublisher<Double> nearest;
    private List<Vec3> shown = List.of();
    private int color;
    private boolean filled;
    private Triggers triggers;
    private Prices prices;
    private Tracker tracker;
    private NodeLoot loot;
    private Runnable publish;
    private Runnable updateRates;
    private long lastMined = -1;
    private long nestUntil;
    private SkyblockState state;
    /** The Endermites of a nest drop it, up to a few minutes after the node. */
    private static final String GEL = "MITE_GEL";
    private final PutAway put = new PutAway();
    private static final long NEST_MILLIS = 180_000;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        particles = context.service(Particles.class);
        changes = context.service(BlockChanges.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        near = context.own(values.publish(NEAR));
        nearest = context.own(values.publish(NEAREST));
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        tracker = context.service(Trackers.class).tracker(Id.of("ender_nodes"));
        state = context.service(SkyblockState.class);
        context.on(ItemGained.class, gain -> {
            if (gain.id().equals(GEL)) gel(put.arrived(gain.count(), clock.millis()));
        });
        context.on(ItemLost.class, loss -> {
            if (loss.id().equals(GEL)) put.away(loss.count(), clock.millis());
        });
        context.on(InventoryShifted.class, shift -> {
            int net = shift.net().getOrDefault(GEL, 0);
            if (net < 0) put.away(-net, clock.millis());
        });
        context.on(ChatReceived.class, this::sacks);
        publish = publishers(context);
        context.own((Subscription) this::stop);
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        // A same-island warp clears the world snapshot before the sidebar server id arrives.
        context.on(MobsUpdated.class, update -> {
            if (update.self().isEmpty()) reset();
        });
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            reset();
            publish.run();
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            loot = null;
            reset();
            publish.run();
        }));
        for (var setting : List.of(OUTLINE, FILLED, COLOR, RANGE, HOLD)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(settings.onChange(TRACKER, ignored -> publish.run()));
        context.own(settings.onChange(HUD, ignored -> publish.run()));
        context.on(ParticleSent.class, this::particle);
        context.on(BlockChanged.class, change -> {
            if (packets != null && (BLOCKS.contains(change.from()) || BLOCKS.contains(change.to()))
                    && watch.remove(change.position())) refresh();
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), EnderNodePatterns.FOUND, this::mine));
        context.own(context.service(Hud.class).add(NodeCard.widget()));
        context.scheduler().every(10, () -> {
            refresh();
            if (tracker.session("nodes") != lastMined
                    || values.get(NPC).filter(npc -> npc != (prices.valuation() == Valuation.NPC)).isPresent()) {
                publish.run();
            } else if (lastMined > 0 && tracking()) {
                updateRates.run();
            }
        });
        refresh();
        publish.run();
    }

    private void stop() {
        if (packets != null) {
            packets.close();
            blocks.close();
            packets = null;
        }
        watch.clear();
    }

    private void reset() {
        watch.clear();
        refresh();
    }

    // The HUD editor temporarily activates every island's features for their previews.
    private boolean inEnd() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("the_end"::equals).isPresent();
    }

    private void refresh() {
        if (inEnd() && settings.get(OUTLINE) && particles.sentAvailable()) {
            if (packets == null) {
                packets = particles.watchSent(TYPES);
                blocks = changes.watch(BLOCKS);
            }
        } else {
            stop();
        }
        watch.holdMillis(settings.get(HOLD) * 1000);
        Vec3 feet = packets == null ? null : player.feet().orElse(null);
        if (feet == null) {
            near.clear();
            nearest.clear();
            draw(List.of());
            return;
        }
        long range = settings.get(RANGE);
        var corners = watch.confirmed(clock.millis()).stream().map(NodeWatch.Node::corner)
                .filter(p -> distance(p, feet) <= range)
                .sorted(Comparator.comparingDouble(p -> distance(p, feet))).limit(16).toList();
        draw(corners);
        if (values.get(NEAR).orElse(-1L) != corners.size()) near.set((long) corners.size());
        if (corners.isEmpty()) nearest.clear();
        else {
            double closest = distance(corners.getFirst(), feet);
            if (values.get(NEAREST).orElse(-1.0) != closest) nearest.set(closest);
        }
    }

    private static double distance(Vec3 corner, Vec3 feet) {
        return corner.add(.5, .5, .5).distanceTo(feet);
    }

    private void draw(List<Vec3> corners) {
        int argb = ColorCode.of(settings.get(COLOR), COLOR);
        boolean fill = settings.get(FILLED);
        if (shown.equals(corners) && (shown.isEmpty() || color == argb && filled == fill)) return;
        shown = corners;
        color = argb;
        filled = fill;
        shapes.set(corners.stream().map(p -> new Shape.Outline(
                Box.block((int) p.x(), (int) p.y(), (int) p.z()).grow(.002), argb, fill, false)).toList());
    }

    private void particle(ParticleSent packet) {
        if (packets == null || !TYPES.contains(packet.type()) || !particles.sentAvailable()) return;
        var hit = NodeFace.of(packet.position()).orElse(null);
        if (hit == null) return;
        var feet = player.feet().orElse(null);
        if (feet == null || feet.distanceTo(packet.position()) > settings.get(RANGE)) return;
        double distance = distance(hit.corner(), feet);
        if (distance <= settings.get(RANGE) && watch.particle(packet.type(), hit, packet.atMillis())) {
            refresh();
            triggers.fire(Id.of("ender_nodes.found"), Map.of("x", hit.x(), "y", hit.y(), "z", hit.z(),
                    "distance", distance));
        }
    }

    private void removeMined() {
        if (packets == null) return;
        var nodes = watch.confirmed(clock.millis()).stream().map(NodeWatch.Node::corner).toList();
        Vec3 target = player.targetAvailable() ? player.target().map(TargetBlock::position).orElse(null) : null;
        if (target != null && nodes.contains(target)) watch.remove(target);
        else player.feet().ifPresent(feet -> nodes.stream().filter(p -> distance(p, feet) <= 6)
                .min(Comparator.comparingDouble(p -> distance(p, feet))).ifPresent(watch::remove));
        refresh();
    }

    private void mine(TextMatch match) {
        removeMined();
        if (!tracking()) return;
        var drop = NodeLoot.read(match);
        tracker.count("nodes", 1);
        var coins = drop.value(this::dropPrice);
        if (drop.nest()) {
            tracker.count("nests", 1);
            if (clock.millis() >= nestUntil) put.clear();
            nestUntil = clock.millis() + NEST_MILLIS;
        } else {
            add(drop.name(), drop.amount(), coins);
        }
        publish.run();
        triggers.fire(Id.of("ender_nodes.mined"), Map.of("item", drop.name(), "amount", drop.amount(),
                "value", coins.isPresent() ? Math.round(coins.getAsDouble()) : -1L,
                "session", (long) tracker.session("nodes")));
        if (drop.nest()) triggers.fire(Id.of("ender_nodes.nest"), Map.of("session", (long) tracker.session("nests")));
    }

    private OptionalDouble dropPrice(String name) {
        var id = prices.idForName(name);
        if (id.isEmpty()) return OptionalDouble.empty();
        String key = id.get();
        var sale = prices.worthOf(key);
        long essence = DraconicAltar.essence(key);
        if (essence == 0) return sale;
        double altar = DraconicAltar.proceeds(essence, prices, SaleFees.of(values));
        if (altar <= 0 || altar <= sale.orElse(0)) return sale;
        tracker.count("altar", 1);
        return OptionalDouble.of(altar);
    }

    private void add(String name, long amount, OptionalDouble coins) {
        String key = counter(name);
        tracker.count(key, amount);
        if (coins.isPresent()) {
            tracker.count("coins", coins.getAsDouble());
            tracker.count("value_" + key, coins.getAsDouble());
        } else {
            tracker.count("unpriced", 1);
            tracker.count("missing_" + key, 1);
        }
    }

    private void gel(long count) {
        if (count <= 0 || clock.millis() >= nestUntil || !tracking()) return;
        var unit = prices.worthOf(GEL);
        add("Mite Gel", count, unit.isPresent() && unit.getAsDouble() > 0
                ? OptionalDouble.of(unit.getAsDouble() * count) : OptionalDouble.empty());
        publish.run();
    }

    private void sacks(ChatReceived event) {
        if (clock.millis() >= nestUntil || !event.text().startsWith("[Sacks]") || event.hover().isEmpty()
                || !state.compiled(SackPatterns.SUMMARY).matcher(event.text()).matches()) return;
        var pattern = state.compiled(SackPatterns.ROW);
        for (String part : event.hover()) for (String line : part.lines().toList()) {
            var row = pattern.matcher(line);
            if (row.matches() && row.group("delta").startsWith("+") && row.group("item").strip().equals("Mite Gel")) {
                long count = Long.parseLong(row.group("delta").replace(",", "").replace("+", ""));
                gel(put.arrived(count, clock.millis()));
            }
        }
    }

    private boolean tracking() {
        return inEnd() && settings.get(TRACKER) && values.get(SkyblockValues.PROFILE_ID).isPresent();
    }

    private String counter(String name) {
        if (loot == null) {
            loot = new NodeLoot();
            for (int i = 0; i < NodeLoot.LIMIT; i++) {
                var label = tracker.label("name_" + i);
                if (label.isEmpty()) break;
                loot.counter(label.get());
            }
        }
        int slot = loot.size();
        String key = loot.counter(name);
        if (loot.size() > slot) {
            tracker.setLabel("name_" + slot, name);
            tracker.setLabel(key, name);
        }
        return key;
    }

    private List<NodeCard.Row> top() {
        return tracker.sessionCounters().stream().filter(k -> k.startsWith("drop_"))
                .map(k -> new NodeCard.Row(tracker.label(k).orElse("Other"), (long) tracker.session(k),
                        tracker.session("value_" + k), tracker.session("missing_" + k) > 0))
                .sorted(Comparator.comparingDouble(NodeCard.Row::coins).thenComparingLong(NodeCard.Row::count)
                        .reversed().thenComparing(NodeCard.Row::name)).limit(3).toList();
    }

    private Runnable publishers(FeatureContext context) {
        var mined = context.own(values.publish(MINED));
        var total = context.own(values.publish(TOTAL));
        var rate = context.own(values.publish(PER_HOUR));
        var nests = context.own(values.publish(NESTS));
        var drops = context.own(values.publish(DROPS));
        var profit = context.own(values.publish(PROFIT));
        var hourly = context.own(values.publish(PROFIT_PER_HOUR));
        var unpriced = context.own(values.publish(UNPRICED));
        var npc = context.own(values.publish(NPC));
        var card = context.own(values.publish(NodeCard.CARD));
        updateRates = () -> {
            set(rate, PER_HOUR, tracker.perHour("nodes"));
            set(hourly, PROFIT_PER_HOUR, Math.round(tracker.perHour("coins")));
        };
        return () -> {
            lastMined = (long) tracker.session("nodes");
            if (!tracking()) {
                for (var publisher : List.of(mined, total, rate, nests, drops, profit, hourly, unpriced, npc, card)) {
                    publisher.clear();
                }
                return;
            }
            set(mined, MINED, lastMined);
            set(total, TOTAL, (long) tracker.total("nodes"));
            updateRates.run();
            set(nests, NESTS, (long) tracker.session("nests"));
            set(profit, PROFIT, Math.round(tracker.session("coins")));
            long missing = (long) tracker.session("unpriced");
            set(unpriced, UNPRICED, missing > 0);
            set(npc, NPC, prices.valuation() == Valuation.NPC);
            var rows = top();
            if (rows.isEmpty()) drops.clear();
            else set(drops, DROPS, rows.stream().map(r -> r.name() + " " + r.count()).collect(Collectors.joining(" · ")));
            if (settings.get(HUD) && lastMined > 0) set(card, NodeCard.CARD, new NodeCard.View(rows, missing, tracker.session("altar") > 0));
            else card.clear();
        };
    }

    private <T> void set(ValuePublisher<T> publisher, ValueKey<T> key, T next) {
        if (!next.equals(values.get(key).orElse(null))) publisher.set(next);
    }
}
