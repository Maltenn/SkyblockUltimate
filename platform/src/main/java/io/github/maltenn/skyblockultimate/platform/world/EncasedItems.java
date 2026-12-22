package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import java.util.List;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Items that stands show inside ice and the like, only while the player can see the item itself. */
final class EncasedItems {
    private static final EquipmentSlot[] SLOTS = EquipmentSlot.values();

    private EncasedItems() {}

    static void read(ArmorStand stand, Set<String> blocks, ClientLevel level, LocalPlayer player,
            List<Facts.SeenEntity> seen) {
        ItemStack item = onlyOnHead(stand);
        if (item == null) return;
        // A plain player head is somebody's portrait, and its name is theirs.
        if (item.is(Items.PLAYER_HEAD) && !item.has(DataComponents.CUSTOM_NAME)) return;
        // The middle of the drawn head slot. A marker stand has no size, so its eyes say nothing.
        Vec3 at = stand.position().add(0, stand.isSmall() ? .9 : 1.7, 0);
        BlockPos pos = BlockPos.containing(at);
        String block = id(level.getBlockState(pos));
        if (!blocks.contains(block)) {
            pos = stand.blockPosition().above(2);
            block = id(level.getBlockState(pos));
            if (!blocks.contains(block)) return;
        }
        if (!inSight(level, player, at)) return;
        seen.add(new Facts.SeenEntity(stand.getId(), Facts.SeenEntity.ENCASED_ITEM,
                GameTexts.plain(item.getHoverName()), pos.getX(), pos.getY(), pos.getZ(), 0, 0, block, null));
    }

    private static ItemStack onlyOnHead(ArmorStand stand) {
        var head = stand.getItemBySlot(EquipmentSlot.HEAD);
        if (head.isEmpty()) return null;
        for (var slot : SLOTS) {
            if (slot != EquipmentSlot.HEAD && !stand.getItemBySlot(slot).isEmpty()) return null;
        }
        return head;
    }

    private static String id(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    /** From the eyes to the item, past ice and glass. The game's own line of sight stops at them. */
    private static boolean inSight(ClientLevel level, LocalPlayer player, Vec3 item) {
        Vec3 eye = player.getEyePosition();
        var context = CollisionContext.of(player);
        return BlockGetter.traverseBlocks(eye, item, level, (world, pos) -> {
            var state = world.getBlockState(pos);
            // Blue ice is of the same kind but opaque, which is why it occludes.
            if (state.isAir() || state.getBlock() instanceof HalfTransparentBlock && !state.canOcclude()) return null;
            return state.getVisualShape(world, pos, context).clip(eye, item, pos) == null ? null : false;
        }, world -> true);
    }
}
