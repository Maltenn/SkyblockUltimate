package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GroundItem;
import io.github.maltenn.skyblockultimate.api.world.GroundItems;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * Name and worth over dropped items that are worth walking to. Equal items lying together share one label.
 * The game does not say whose a drop is, so neither do we.
 */
@RegisterFeature(id = "combat.ground_loot")
public final class GroundLoot implements Feature {
    private static final String PREFIX = "combat.ground_loot.";
    public static final Setting<Long> SHOW_FROM = Setting.wholeNumber(PREFIX + "show_from", 50_000, 0, 1_000_000_000);
    public static final Setting<Long> MAX = Setting.wholeNumber(PREFIX + "max", 5, 1, 20);
    /** Places where dropped items are no mob loot. */
    static final Set<String> QUIET = Set.of("private_island", "garden", "dungeon", "dungeon_hub");
    private static final double TOGETHER = 3;
    private static final double UP = 0.8;
    private static final double LINE = 0.3;

    private Settings settings;
    private Prices prices;
    private GroundItems ground;
    private WorldShapes.Handle shapes;
    private Subscription need;
    private List<GroundItem> shown = List.of();
    private Set<Integer> elsewhere = Set.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        ground = context.service(GroundItems.class);
        Values values = context.service(Values.class);
        shown = List.of();
        elsewhere = Set.of();
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(() -> demand(""));
        demand(values.get(SkyblockValues.ISLAND).orElse(""));
        context.own(values.observe(SkyblockValues.ISLAND, island -> demand(island.orElse(""))));
        context.own(settings.onChange(SHOW_FROM, ignored -> draw()));
        context.own(settings.onChange(MAX, ignored -> draw()));
        context.on(PricesUpdated.class, ignored -> draw());
        context.scheduler().every(1, () -> {
            var now = ground.current();
            var named = ground.labelled();
            if (now == shown && named == elsewhere) return;
            shown = now;
            elsewhere = named;
            draw();
        });
    }

    private void demand(String island) {
        boolean wanted = !island.isEmpty() && !QUIET.contains(Islands.id(island));
        if (wanted && need == null) {
            need = ground.need();
        } else if (!wanted && need != null) {
            need.close();
            need = null;
        }
    }

    private static final class Pile {
        final SkyblockItem item;
        final String key;
        final Vec3 at;
        final OptionalDouble one;
        long count;

        Pile(GroundItem first, String key, OptionalDouble one) {
            item = first.item();
            at = first.position();
            this.key = key;
            this.one = one;
        }

        double worth() {
            return one.orElse(0) * count;
        }
    }

    private void draw() {
        if (shown.isEmpty()) {
            shapes.set(List.of());
            return;
        }
        var piles = new ArrayList<Pile>();
        for (GroundItem each : shown) {
            // Another feature names this one already, such as your own catch.
            if (elsewhere.contains(each.id())) continue;
            String key = prices.priceKey(each.item());
            Pile pile = null;
            for (Pile other : piles) {
                if (other.key.equals(key) && other.item.name().equals(each.item().name())
                        && other.at.distanceTo(each.position()) <= TOGETHER) {
                    pile = other;
                    break;
                }
            }
            if (pile == null) {
                pile = new Pile(each, key, prices.worth(each.item()));
                piles.add(pile);
            }
            pile.count += each.item().count();
        }
        long from = settings.get(SHOW_FROM);
        // NPC prices say little about a rare drop, and an item without a price may be the best of all.
        boolean npc = prices.valuation() == Valuation.NPC;
        piles.removeIf(pile -> {
            boolean worthy = pile.one.isPresent() && pile.worth() >= from;
            return !worthy && !((npc || pile.one.isEmpty()) && rare(pile.item));
        });
        piles.sort(Comparator.comparingDouble(Pile::worth).reversed());
        var tags = new ArrayList<Shape.Label>();
        for (Pile pile : piles.subList(0, (int) Math.min(settings.get(MAX), piles.size()))) {
            Vec3 at = pile.at.add(0, UP, 0);
            // Different drops of one mob lie on top of each other: stack their names.
            for (int i = 0; i < tags.size(); i++) {
                Vec3 other = tags.get(i).position();
                if (Math.hypot(other.x() - at.x(), other.z() - at.z()) < 1 && Math.abs(other.y() - at.y()) < LINE - 0.01) {
                    at = new Vec3(at.x(), other.y() + LINE, at.z());
                    i = -1;
                }
            }
            tags.add(new Shape.Label(at, text(pile, npc),
                    0xFF000000 | pile.item.rarity().orElse(Rarity.COMMON).rgb(), false, false));
        }
        shapes.set(tags);
    }

    private static boolean rare(SkyblockItem item) {
        return item.rarity().orElse(Rarity.COMMON).compareTo(Rarity.EPIC) >= 0;
    }

    private static String text(Pile pile, boolean npc) {
        String name = pile.count > 1 ? pile.count + "x " + pile.item.name() : pile.item.name();
        long worth = Math.round(pile.worth());
        return worth < 1 ? name : name + " · " + CompactNumber.format(worth, 3) + (npc ? " NPC" : "");
    }
}
