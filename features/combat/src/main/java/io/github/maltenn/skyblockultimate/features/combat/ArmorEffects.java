package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ClearView;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Hides what whirls around the player in Crimson armor, whose Dominus bonus swipes at everything near with every
 * hit at ten stacks (Marc, 2026-12-30). Drawing only: the swipes hit as before.
 */
@RegisterFeature(id = "combat.armor_effects")
public final class ArmorEffects implements Feature {
    /** Bosses draw warnings with these. */
    private static final Set<String> DUST = Set.of("minecraft:dust", "minecraft:dust_color_transition");
    /** No reference says which kind a swipe is drawn with, so these are all that fit a slash. Not seen live by us. */
    static final Set<String> KINDS = Set.of("minecraft:dust", "minecraft:dust_color_transition", "minecraft:sweep_attack",
            "minecraft:crit", "minecraft:enchanted_hit", "minecraft:flame", "minecraft:small_flame",
            "minecraft:soul_fire_flame", "minecraft:lava", "minecraft:smoke", "minecraft:large_smoke");
    /** Swing range is 3 blocks, and ten stacks add one. */
    static final double RADIUS = 4.5;
    /** Dominus begins with two pieces. */
    private static final int PIECES = 2;
    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);

    private Values values;
    private Particles particles;
    private RenderLimits limits;
    private Set<String> hidden = Set.of();
    private Subscription rule;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        particles = context.service(Particles.class);
        limits = context.service(RenderLimits.class);
        hidden = Set.of();
        context.own((Subscription) this::release);
        for (var piece : ARMOR) context.own(values.observe(piece, ignored -> update()));
        context.own(values.observe(InFight.WHAT, ignored -> update()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> update()));
        // What another feature reads to help the player stays in sight.
        context.scheduler().every(10, () -> {
            if (rule != null) update();
        });
        update();
    }

    private Set<String> kinds() {
        int worn = 0;
        for (var piece : ARMOR) if (values.get(piece).filter(ArmorEffects::crimson).isPresent()) worn++;
        if (worn < PIECES) return Set.of();
        var kinds = new HashSet<>(KINDS);
        kinds.removeAll(particles.watched());
        if (InFight.now(values) || InFight.dungeon(values) || InFight.kuudra(values)) kinds.removeAll(DUST);
        return kinds;
    }

    /** CRIMSON_CHESTPLATE, and with a tier in front such as INFERNAL_CRIMSON_CHESTPLATE. */
    static boolean crimson(SkyblockItem item) {
        String id = item.id();
        return id.startsWith("CRIMSON_") || id.contains("_CRIMSON_");
    }

    private void update() {
        var next = kinds();
        if (next.equals(hidden)) return;
        release();
        hidden = next;
        if (!next.isEmpty()) rule = limits.clearView(ClearView.aroundPlayer(next, RADIUS));
    }

    private void release() {
        if (rule != null) rule.close();
        rule = null;
        hidden = Set.of();
    }
}
