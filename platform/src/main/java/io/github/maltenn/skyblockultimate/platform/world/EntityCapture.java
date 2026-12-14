package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.world.MobState;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

/**
 * Reads the entities near the player into {@link Facts.Entities}, every few ticks and only while a
 * feature needs mobs ({@link MobState#wanted()}). Only what the vanilla client draws is read:
 * invisible bodies are skipped, and an invisible armor stand counts only for the name it shows.
 */
public final class EntityCapture {
    /** Ticks between reads: five times a second is enough for highlights and boss health. */
    private static final int EVERY = 4;
    /** Mobs farther away than this are not read. */
    private static final double RANGE = 48;

    private final FactQueue queue;
    private final MobState mobs;
    private int ticks;

    public EntityCapture(FactQueue queue, MobState mobs) {
        this.queue = queue;
        this.mobs = mobs;
    }

    /** Called once per client tick, before the queue is drained. */
    public void tick(Minecraft client) {
        if (++ticks % EVERY != 0 || !mobs.wanted()) {
            return;
        }
        ClientLevel level = client.level;
        LocalPlayer player = client.player;
        if (level == null || player == null) {
            return;
        }
        double range = RANGE * RANGE;
        List<Facts.SeenEntity> seen = new ArrayList<>();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity == player || !entity.isAlive() || entity.distanceToSqr(player) > range) {
                continue;
            }
            if (entity instanceof ArmorStand stand) {
                Component name = stand.getCustomName();
                if (name != null && stand.isCustomNameVisible()) {
                    seen.add(new Facts.SeenEntity(stand.getId(), Facts.SeenEntity.NAME_TAG, GameTexts.of(name).plain(),
                            stand.getX(), stand.getY(), stand.getZ(), stand.getBbWidth(), stand.getBbHeight()));
                }
            } else if (entity instanceof LivingEntity living && !living.isInvisible()) {
                Component name = living.hasCustomName() && living.isCustomNameVisible() ? living.getCustomName() : null;
                seen.add(new Facts.SeenEntity(living.getId(),
                        living instanceof Player ? Facts.SeenEntity.PLAYER : Facts.SeenEntity.MOB,
                        name == null ? null : GameTexts.of(name).plain(),
                        living.getX(), living.getY(), living.getZ(), living.getBbWidth(), living.getBbHeight()));
            }
        }
        queue.offer(new Facts.Entities(player.getName().getString(), player.getX(), player.getY(), player.getZ(),
                seen));
    }
}
