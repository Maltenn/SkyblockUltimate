package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import io.github.maltenn.skyblockultimate.platform.item.MenuScaleHook;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractSkullBlock;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A set of armor on the player's own model ({@code Element.WornSet}): a render state of its own in the
 * player's skin, handed to the game's entity-in-GUI rendering. The player's entity is only read. A
 * state is made once for each set, and anew when the skin changes; a frame costs one entity draw for
 * each set on screen. The game itself keeps one picture for entities in the GUI. Fabric API
 * (PictureInPictureRendererPool) gives every further one in a frame its own, so several sets can stand
 * side by side.
 */
final class WornFigure {
    /** An item as the game sent it, without its lore. */
    record StackLook(ItemStack stack) implements WornPiece.Look {
        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof StackLook look && ItemStack.isSameItemSameComponents(stack, look.stack);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(stack);
        }
    }

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET};
    /** Blocks from the soles to the top of a skull, with a little air. */
    private static final float TALL = 2.3f;
    /** The height on the model put at the well's centre. */
    private static final float CENTRE = 0.92f;
    /** Turned a little, so the side of the chest and arm show; the head looks back at the player. */
    private static final float BODY_TURN = 20;
    private static final float HEAD_TURN = -12;

    private final Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
    private final Quaternionf camera = new Quaternionf();
    private final Vector3f offset = new Vector3f(0, CENTRE, 0);
    /** A Wardrobe page holds nine sets, and one more may be under the pointer. */
    private static final int MOST = 12;

    /** @param state null when the set cannot be drawn: then the icons show */
    private record Built(List<WornPiece> pieces, AvatarRenderState state) {}

    /** The last one drawn at the end. */
    private final List<Built> built = new ArrayList<>();
    private PlayerSkin builtSkin;
    private int builtParts;
    /** Weak: this outlives every server, and a level holds all of its chunks. */
    private WeakReference<Object> builtLevel = new WeakReference<>(null);
    private long builds;
    private long draws;

    /** Forget the figure, for example when the item list changed. */
    void clear() {
        built.clear();
    }

    long builds() {
        return builds;
    }

    long draws() {
        return draws;
    }

    /** Draws the set, or returns false when it cannot. {@code byId} makes a picture of a SkyBlock id. */
    boolean draw(GuiGraphicsExtractor graphics, List<WornPiece> pieces, float x, float y, float width, float height,
            Function<String, ItemStack> byId) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            return false;
        }
        PlayerSkin skin = player.getSkin();
        int parts = 0;
        for (PlayerModelPart part : PlayerModelPart.values()) {
            if (player.isModelPartShown(part)) {
                parts |= part.getMask();
            }
        }
        if (builtLevel.get() != client.level || skin != builtSkin || parts != builtParts) {
            built.clear();
            builtLevel = new WeakReference<>(client.level);
            builtSkin = skin;
            builtParts = parts;
        }
        AvatarRenderState state = state(client, player, pieces, byId);
        if (state == null) {
            return false;
        }
        var pose = graphics.pose();
        float sx = 1;
        float tx = 0;
        float ty = 0;
        if (MenuScaleHook.frame() == 1) {
            // The game ignores the pose here; under a menu scale our own hook applies it.
            sx = pose.m00();
            tx = pose.m20();
            ty = pose.m21();
        }
        graphics.entity(state, height / TALL * sx, offset, rotation, camera, Math.round(x * sx + tx),
                Math.round(y * sx + ty), Math.round((x + width) * sx + tx), Math.round((y + height) * sx + ty));
        draws++;
        return true;
    }

    private AvatarRenderState state(Minecraft client, LocalPlayer player, List<WornPiece> pieces,
            Function<String, ItemStack> byId) {
        int at = find(pieces);
        // The panel hands over the same lists every frame, so nothing is compared piece by piece then.
        Built found = at >= 0 ? built.remove(at) : null;
        if (found == null) {
            if (built.size() >= MOST) built.removeFirst();
            found = new Built(pieces, build(client, player, pieces, byId));
            builds++;
        } else if (found.pieces() != pieces) {
            found = new Built(pieces, found.state());
        }
        built.add(found);
        return found.state();
    }

    private int find(List<WornPiece> pieces) {
        for (int i = 0; i < built.size(); i++) if (built.get(i).pieces() == pieces) return i;
        for (int i = 0; i < built.size(); i++) if (built.get(i).pieces().equals(pieces)) return i;
        return -1;
    }

    private static AvatarRenderState build(Minecraft client, LocalPlayer player, List<WornPiece> pieces,
            Function<String, ItemStack> byId) {
        ItemStack[] stacks = new ItemStack[SLOTS.length];
        for (int i = 0; i < SLOTS.length; i++) {
            WornPiece piece = pieces.get(i);
            stacks[i] = piece.empty() ? ItemStack.EMPTY
                    : piece.look().orElse(null) instanceof StackLook look ? look.stack() : byId.apply(piece.itemId());
            if (stacks[i] == null || stacks[i].isEmpty() && !piece.empty()) {
                return null;
            }
        }
        AvatarRenderState made = NpcDialogueHost.standIn("");
        made.id = -1; // nobody's: the armor filter only knows players
        made.skin = player.getSkin();
        made.showHat = player.isModelPartShown(PlayerModelPart.HAT);
        made.showJacket = player.isModelPartShown(PlayerModelPart.JACKET);
        made.showLeftPants = player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        made.showRightPants = player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
        made.showLeftSleeve = player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        made.showRightSleeve = player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        made.speedValue = 1;
        made.bodyRot = 180 - BODY_TURN;
        made.yRot = -HEAD_TURN;
        made.headEquipment = renderable(stacks[0], SLOTS[0]);
        made.chestEquipment = renderable(stacks[1], SLOTS[1]);
        made.legsEquipment = renderable(stacks[2], SLOTS[2]);
        made.feetEquipment = renderable(stacks[3], SLOTS[3]);
        // As the game prepares a worn head: a skull with its skin, armor, or any other item as a hat.
        ItemStack head = stacks[0];
        if (head.getItem() instanceof BlockItem item && item.getBlock() instanceof AbstractSkullBlock skull) {
            made.wornHeadType = skull.getType();
            made.wornHeadProfile = head.get(DataComponents.PROFILE);
        } else if (!head.isEmpty() && made.headEquipment.isEmpty()) {
            client.getItemModelResolver().updateForLiving(made.headItem, head, ItemDisplayContext.HEAD, player);
        }
        return made;
    }

    private static ItemStack renderable(ItemStack stack, EquipmentSlot slot) {
        return HumanoidArmorLayer.shouldRender(stack, slot) ? stack : ItemStack.EMPTY;
    }
}
