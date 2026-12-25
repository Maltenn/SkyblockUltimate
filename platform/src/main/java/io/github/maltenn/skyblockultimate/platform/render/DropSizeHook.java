package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.render.DropSizeRegistry;
import io.github.maltenn.skyblockultimate.platform.item.ItemBridge;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.slf4j.LoggerFactory;

/** Client thread. Only the extracted scale travels with the draw state. */
public final class DropSizeHook {
    public interface Applied {}

    public interface State {
        float sbu$dropSize();
        void sbu$dropSize(float scale);
    }

    private record Drop(ItemStack stack, Rarity rarity) {}

    private static final Int2ObjectOpenHashMap<Drop> CACHE = new Int2ObjectOpenHashMap<>();
    private static DropSizeRegistry registry;
    private static ClientLevel level;
    private static ItemBridge items;
    private static Map<Rarity, Integer> rules = Map.of();
    private static float[] scales;
    private static PoseStack.Pose scratch;
    private static boolean failed;

    private DropSizeHook() {}

    public static boolean available() {
        return !failed && Applied.class.isAssignableFrom(ItemEntityRenderer.class)
                && State.class.isAssignableFrom(ItemEntityRenderState.class);
    }

    public static void tick(Minecraft client, DropSizeRegistry service, boolean skyblock) {
        if (failed) return;
        registry = service;
        try {
            boolean ready = available();
            service.report(ready);
            var next = ready && skyblock && client.level != null ? service.current() : Map.<Rarity, Integer>of();
            ClientLevel world = next.isEmpty() ? null : client.level;
            if (world != level) {
                CACHE.clear();
                items = null;
                level = world;
            }
            if (next == rules || next.equals(rules)) return;
            rules = next;
            if (next.isEmpty()) {
                scales = null;
                return;
            }
            float[] table = new float[Rarity.values().length];
            Arrays.fill(table, 1f);
            next.forEach((rarity, percent) -> table[rarity.ordinal()] = percent / 100f);
            scales = table;
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    public static void extract(ItemEntity entity, ItemEntityRenderState state) {
        try {
            if (!(state instanceof State target)) return;
            target.sbu$dropSize(1f);
            if (scales == null) return;
            Rarity rarity = cachedRarity(entity);
            if (rarity != null) target.sbu$dropSize(scales[rarity.ordinal()]);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    /** A drawn item much larger than its box would vanish at the edge of the screen. */
    public static AABB seen(ItemEntity entity, AABB box) {
        if (scales == null) return box;
        try {
            Rarity rarity = cachedRarity(entity);
            float factor = rarity == null ? 1 : scales[rarity.ordinal()];
            if (factor <= 1.5f) return box;
            double side = box.getXsize() * (factor - 1) / 2;
            return new AABB(box.minX - side, box.minY, box.minZ - side,
                    box.maxX + side, box.maxY + box.getYsize() * 2 * factor, box.maxZ + side);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
            return box;
        }
    }

    static Rarity cachedRarity(ItemEntity entity) {
        int id = entity.getId();
        ItemStack stack = entity.getItem();
        Drop drop = CACHE.get(id);
        if (drop == null || drop.stack() != stack) {
            drop = new Drop(stack, rarity(stack));
            CACHE.put(id, drop);
            if (CACHE.size() > 2048) CACHE.clear();
        }
        return drop.rarity();
    }

    static void releaseCache() {
        if (scales == null) {
            CACHE.clear();
            items = null;
        }
    }

    private static Rarity rarity(ItemStack stack) {
        var style = stack.get(DataComponents.TOOLTIP_STYLE);
        if (style != null && style.getNamespace().equals("hypixel_skyblock")) {
            var parsed = Rarity.parse(style.getPath());
            if (parsed.isPresent()) return parsed.get();
        }
        if (items == null) items = new ItemBridge();
        return items.read(stack).flatMap(SkyblockItem::rarity).orElse(null);
    }

    public static void apply(ItemEntityRenderState state, PoseStack poses, AABB bounds) {
        if (scales == null) return;
        try {
            float factor = ((State) state).sbu$dropSize();
            if (factor == 1f) return;
            // Stage both operations before touching vanilla's pushed pose. Keep minY fixed.
            if (scratch == null) scratch = new PoseStack.Pose();
            scratch.set(poses.last());
            scratch.translate(0f, (float) bounds.minY * (1f - factor), 0f);
            scratch.scale(factor, factor, factor);
            poses.last().set(scratch);
        } catch (RuntimeException | LinkageError | AssertionError error) {
            fail(error);
        }
    }

    private static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        scales = null;
        CACHE.clear();
        items = null;
        level = null;
        if (registry != null) registry.report(false);
        LoggerFactory.getLogger(DropSizeHook.class).warn("Using vanilla dropped item sizes", error);
    }
}
