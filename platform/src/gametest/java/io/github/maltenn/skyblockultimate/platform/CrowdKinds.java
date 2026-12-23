package io.github.maltenn.skyblockultimate.platform;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Rotations;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/** Crowds of one kind for {@link CrowdGameTest}, the same every run. */
final class CrowdKinds {
    private static final List<Integer> PLAYERS = new ArrayList<>();

    private CrowdKinds() {
    }

    /** In front of the player, spread over the view. */
    private static Vec3 ahead(int seed, double from, double to) {
        double angle = (((seed * 0.6180339887) % 1) - 0.5) * 0.9;
        double distance = from + ((seed * 0.7548776662) % 1) * (to - from);
        return new Vec3(0.5 - Math.sin(angle) * distance, -60, 0.5 + Math.cos(angle) * distance);
    }

    /** All around the player, as decoration blocks are. */
    private static BlockPos around(int seed, double from, double to) {
        double angle = seed * 2.39996323;
        double distance = from + ((seed * 0.7548776662) % 1) * (to - from);
        return BlockPos.containing(Math.sin(angle) * distance, -60 + seed % 4, Math.cos(angle) * distance);
    }

    /** Only the client knows them, as only it has to draw them. */
    static void players(ClientLevel level, int count) {
        for (int i = 0; i < count; i++) {
            RemotePlayer player = new RemotePlayer(level, new GameProfile(new UUID(0x4000L | i, i), "Crowd" + i));
            player.setId(1_000_000 + i);
            Vec3 at = ahead(i, 5, 40);
            player.snapTo(at.x, at.y, at.z, i * 40, 0);
            player.setYHeadRot(i * 40);
            player.setYBodyRot(i * 40);
            player.setOldPosAndRot();
            dress(player, i);
            level.addEntity(player);
            PLAYERS.add(player.getId());
        }
    }

    private static void dress(LivingEntity player, int i) {
        if (i % 4 != 0) {
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.PLAYER_HEAD));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        }
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
    }

    static void mannequins(ServerLevel level, int count) {
        for (int i = 0; i < count; i++) {
            Mannequin player = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.COMMAND);
            Vec3 at = ahead(i + 500, 5, 40);
            player.snapTo(at.x, at.y, at.z, i * 40, 0);
            player.setNoGravity(true);
            dress(player, i);
            level.addFreshEntity(player);
        }
    }

    static void removePlayers(ClientLevel level) {
        for (int id : PLAYERS) level.removeEntity(id, Entity.RemovalReason.DISCARDED);
        PLAYERS.clear();
    }

    static void mobs(ServerLevel level, int count) {
        List<EntityType<? extends Mob>> types = List.of(EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.SPIDER,
                EntityTypes.WOLF, EntityTypes.COW, EntityTypes.ENDERMAN);
        for (int i = 0; i < count; i++) {
            Mob mob = types.get(i % types.size()).create(level, EntitySpawnReason.COMMAND);
            Vec3 at = ahead(i, 6, 40);
            mob.snapTo(at.x, at.y, at.z, i * 40, 0);
            mob.setNoAi(true);
            mob.setSilent(true);
            mob.setPersistenceRequired();
            if (i % 6 < 2) mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            level.addFreshEntity(mob);
        }
    }

    static void frames(ServerLevel level, int count) {
        for (int i = 0; i < count; i++) {
            BlockPos at = new BlockPos(i % 20 - 10, -60 + i / 20, 14);
            level.setBlockAndUpdate(at.south(), Blocks.STONE.defaultBlockState());
            ItemFrame frame = new ItemFrame(level, at, Direction.NORTH);
            frame.setItem(new ItemStack(i % 2 == 0 ? Items.DIAMOND_SWORD : Items.GOLD_BLOCK));
            level.addFreshEntity(frame);
        }
    }

    static void heads(ServerLevel level, int count) {
        for (int i = 0; i < count; i++) {
            level.setBlockAndUpdate(around(i, 6, 45), Blocks.PLAYER_HEAD.defaultBlockState()
                    .setValue(BlockStateProperties.ROTATION_16, i % 16));
        }
    }

    static void signs(ServerLevel level, int count) {
        for (int i = 0; i < count; i++) {
            BlockPos at = around(i + 5000, 6, 30);
            level.setBlockAndUpdate(at, Blocks.OAK_SIGN.defaultBlockState()
                    .setValue(BlockStateProperties.ROTATION_16, i % 16));
            if (level.getBlockEntity(at) instanceof SignBlockEntity sign) {
                List<Component> lines = List.of(Component.literal("Shop"), Component.literal("Right click"),
                        Component.empty(), Component.empty());
                sign.setText(new SignText(lines, lines, DyeColor.BLACK, false), SignTextSlot.FRONT);
            }
        }
    }

    /** Items of every shape right in front, turned every way: flat, blocks, enchanted, see-through, in both hands. */
    static void items(ServerLevel level) {
        List<Item> kinds = List.of(Items.DIAMOND_SWORD, Items.BOW, Items.STONE_STAIRS, Items.GLASS, Items.SLIME_BLOCK,
                Items.TRIDENT, Items.SHIELD, Items.COMPASS, Items.POTION, Items.OAK_FENCE, Items.ANVIL,
                Items.STAINED_GLASS_PANE.pick(DyeColor.LIME));
        for (int i = 0; i < kinds.size() * 2; i++) {
            ItemStack item = new ItemStack(kinds.get(i / 2));
            if (i % 2 == 1) item.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            ArmorStand stand = new ArmorStand(level, -3 + (i % 8) * 0.9, -60 + (i / 8) * 0.8, 3 + (i / 8) * 0.7);
            stand.setYRot(i * 50);
            stand.setInvisible(i % 3 != 0);
            stand.setNoGravity(true);
            stand.setShowArms(true);
            stand.setRightArmPose(new Rotations(i * 35, i * 20, i * 15));
            stand.setItemSlot(EquipmentSlot.MAINHAND, item);
            stand.setItemSlot(EquipmentSlot.OFFHAND, item.copy());
            if (i % 4 == 0) stand.setItemSlot(EquipmentSlot.HEAD, item.copy());
            level.addFreshEntity(stand);
        }
    }

    /** Items on the ground: flat ones, blocks and glass, turned as the game likes, which stays the same for each. */
    static void dropped(ServerLevel level) {
        List<Item> kinds = List.of(Items.DIAMOND_SWORD, Items.GOLD_BLOCK, Items.GLASS, Items.BOW, Items.OAK_FENCE);
        for (int i = 0; i < 20; i++) {
            Vec3 at = ahead(i + 900, 3, 15);
            ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(kinds.get(i % kinds.size())), 0, 0, 0);
            item.setNeverPickUp();
            item.setUnlimitedLifetime();
            level.addFreshEntity(item);
        }
    }
}
