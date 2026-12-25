package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.EndScene;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ParticleRules;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Props;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One sample every five ticks. Keep only skull positions from the previous sample. */
final class CleanupPlan {
    // Skyblocker HeadTextures.java SOULWEAVER_HAUNTED_SKULL, also Odin RenderOptimizer.kt.
    static final String SOUL = "2f24ed6875304fa4a1f0c785b2cb6a6a72563e9f3e24ea55e18178452119aa66";
    // Odin RenderOptimizer.kt HEALER_FAIRY_TEXTURE and TENTACLE_TEXTURE.
    static final String FAIRY = "2eedcffc6a11a3834a28849cc316af7a2752a376d536cf84039cf79108b167ae";
    static final String TENTACLE = "37d83674926b89714e6b5a55470501c04b066dd87bf6c335cddc6e60a1a1a5f5";
    static final String SKULL = "minecraft:skeleton_skull";
    private static final int MAX_SKULLS = 4096;
    private static final ParticleRules EXPLOSIONS = new ParticleRules(
            Map.of("minecraft:explosion", 0, "minecraft:explosion_emitter", 0), Set.of(), 0, 0,
            RenderLimits.BlockBursts.KEEP, false);

    record Options(boolean props, boolean skulls, boolean healer, boolean soulweaver, boolean tentacle,
            boolean archer, boolean explosions) {
        boolean readsMobs() {
            return props || skulls || healer;
        }
    }

    private final CleanupPatterns patterns = new CleanupPatterns();
    private Map<Integer, Vec3> last = new HashMap<>();
    private Map<Integer, Vec3> current = new HashMap<>();
    private final Set<Integer> ids = new HashSet<>();
    private Options previous;
    private Limits result = Limits.NONE;

    void reset() {
        last.clear();
        current.clear();
        ids.clear();
        patterns.clear();
        previous = null;
        result = Limits.NONE;
    }

    Limits sample(String island, Options options, List<NameTag> tags, List<HeadStand> heads,
            List<BlockSeen> blocks, EndScene scene) {
        return sample(island, options, tags, heads, blocks, scene, CleanEnd.clutter(scene), false);
    }

    Limits sample(String island, Options options, List<NameTag> tags, List<HeadStand> heads,
            List<BlockSeen> blocks, EndScene scene, RenderLimits.Clutter clutter, boolean splashes) {
        if (!Islands.id(island).equals("dungeon")) {
            reset();
            return Limits.NONE;
        }
        ids.clear();
        if (options.props || options.healer) {
            patterns.begin();
            for (NameTag tag : tags) {
                boolean hide = switch (patterns.read(tag.text())) {
                    case PROP -> options.props;
                    case ORB -> options.healer;
                    case OTHER -> false;
                };
                if (hide) {
                    ids.add(tag.id());
                    pair(tag.position(), heads);
                }
            }
        } else {
            patterns.clear();
        }
        if (options.skulls) {
            for (BlockSeen block : blocks) {
                if (current.size() >= MAX_SKULLS) break;
                if (block.holder() != BlockSeen.Holder.WORN || !SKULL.equals(block.block())
                        || block.entity().isEmpty()) continue;
                int id = block.entity().getAsInt();
                current.put(id, block.position());
                if (block.position().equals(last.get(id))) ids.add(id);
            }
        }
        var old = last;
        last = current;
        current = old;
        current.clear();
        if (options.equals(previous) && result.endScene().equals(scene) && result.clutter().equals(clutter)
                && result.props().damageNumbers() == splashes && ids.equals(result.props().ids())) {
            return result;
        }
        previous = options;
        var worn = new HashSet<String>();
        if (options.soulweaver) worn.add(SOUL);
        if (options.tentacle) worn.add(TENTACLE);
        var drops = new HashSet<String>();
        if (options.props) {
            drops.add("REVIVE_STONE");
            // UNVERIFIED id: SkyHanni DungeonHideItems.kt knows this item by its name "Journal Entry" only.
            drops.add("JOURNAL_ENTRY");
        }
        if (options.archer) drops.add("minecraft:bone_meal");
        Props props = new Props(ids, worn, options.healer ? Set.of(FAIRY) : Set.of(), drops, splashes);
        result = new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), scene.hide() ? 0 : 100,
                false, false, false, RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE,
                RenderLimits.Distances.NONE, options.explosions ? EXPLOSIONS : ParticleRules.NONE,
                RenderLimits.Dying.NONE, clutter, RenderLimits.Fire.NONE,
                RenderLimits.StatusIcons.NONE, RenderLimits.Lava.NONE, RenderLimits.TreeDebris.NONE, props, scene);
        return result;
    }

    // Provisional offsets. Prefer the closest horizontally to avoid hiding an adjacent display.
    private void pair(Vec3 label, List<HeadStand> heads) {
        HeadStand match = null;
        double best = 0.25;
        for (HeadStand head : heads) {
            Vec3 pos = head.position();
            double below = label.y() - pos.y();
            if (below < 0 || below > 2.5) continue;
            double dx = label.x() - pos.x();
            double dz = label.z() - pos.z();
            double distance = dx * dx + dz * dz;
            if (distance <= best) {
                best = distance;
                match = head;
            }
        }
        if (match != null) ids.add(match.id());
    }
}
