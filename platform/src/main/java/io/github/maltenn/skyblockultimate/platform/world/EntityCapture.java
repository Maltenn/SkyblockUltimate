package io.github.maltenn.skyblockultimate.platform.world;

import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.world.MobState;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/**
 * Reads the entities near the player into {@link Facts.Entities}, every few ticks and only while a
 * feature needs mobs ({@link MobState#wanted()}). Only what the vanilla client draws is read:
 * invisible bodies are skipped, and an invisible armor stand counts only for its displayed name or head.
 */
public final class EntityCapture {
    /** Ticks between reads: five times a second is enough for highlights and boss health. */
    private static final int EVERY = 4;
    /** Mobs farther away than this are not read. */
    private static final double RANGE = 48;

    private final FactQueue queue;
    private final MobState mobs;
    private int ticks;
    private final List<Facts.SeenEntity> unloaded = new ArrayList<>();

    private final Function<String, Optional<String>> resolver;
    private final Map<Integer, Optional<String>> hashes = new HashMap<>();
    private ClientLevel world;
    private boolean readHeads = true;

    public EntityCapture(FactQueue queue, MobState mobs, Function<String, Optional<String>> resolver) {
        this.resolver = resolver;
        this.queue = queue;
        this.mobs = mobs;
        try {
            ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
                hashes.remove(entity.getId());
                if (mobs.wanted() && level == Minecraft.getInstance().level
                        && deadBody(entity)) {
                    unloaded.add(death(entity));
                }
            });
        } catch (LinkageError | RuntimeException unavailable) {
            // The regular scan still captures death animations and low-health disappearances.
        }
    }

    public boolean headsAvailable() {
        return readHeads;
    }

    private void captureHead(ArmorStand stand, List<Facts.SeenEntity> seen) {
        try {
            var stack = stand.getItemBySlot(EquipmentSlot.HEAD);
            if (!stack.is(Items.PLAYER_HEAD)) {
                return;
            }
            var profile = stack.get(DataComponents.PROFILE);
            if (profile == null) {
                return;
            }
            var hash = hashes.computeIfAbsent(stand.getId(), ignored ->
                    profile.partialProfile().properties().get("textures").stream()
                            .findFirst().flatMap(property -> ItemCatalog.textureHash(property.value())));
            hash.ifPresent(texture -> seen.add(new Facts.SeenEntity(stand.getId(), Facts.SeenEntity.HEAD,
                    resolver.apply(texture).orElse("texture:" + texture), stand.getX(), stand.getY(), stand.getZ(),
                    stand.getBbWidth(), stand.getBbHeight(), texture, (long) stand.tickCount)));
        } catch (LinkageError | RuntimeException unavailable) {
            readHeads = false;
            hashes.clear();
            System.getLogger(EntityCapture.class.getName()).log(System.Logger.Level.WARNING,
                    "Flare detection unavailable this session. Deployable timers still use visible tags.", unavailable);
        }
    }

    private static boolean deadBody(Entity entity) {
        return entity instanceof LivingEntity living && !(entity instanceof ArmorStand)
                && !(entity instanceof Player) && !entity.isInvisible() && living.getHealth() <= 0;
    }

    private static Facts.SeenEntity death(Entity entity) {
        return new Facts.SeenEntity(entity.getId(), Facts.SeenEntity.DEAD, null,
                entity.getX(), entity.getY(), entity.getZ(), 0, 0);
    }

    /** Called once per client tick, before the queue is drained. */
    public void tick(Minecraft client) {
        if (world != client.level) {
            world = client.level;
            hashes.clear();
            unloaded.clear();
            mobs.clear();
        }
        if (!mobs.wanted() || client.level == null || client.player == null) {
            unloaded.clear();
            return;
        }
        if (++ticks % EVERY != 0) {
            return;
        }
        ClientLevel level = client.level;
        LocalPlayer player = client.player;
        double range = RANGE * RANGE;
        List<Facts.SeenEntity> seen = new ArrayList<>(unloaded);
        unloaded.clear();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity == player || entity.distanceToSqr(player) > range) {
                continue;
            }
            if (!entity.isAlive()) {
                if (deadBody(entity)) {
                    seen.add(death(entity));
                }
                continue;
            }
            if (entity instanceof ArmorStand stand) {
                Component name = stand.getCustomName();
                if (name != null && stand.isCustomNameVisible()) {
                    seen.add(new Facts.SeenEntity(stand.getId(), Facts.SeenEntity.NAME_TAG, GameTexts.of(name).plain(),
                            stand.getX(), stand.getY(), stand.getZ(), stand.getBbWidth(), stand.getBbHeight(), (long) stand.tickCount));
                } else if (readHeads) {
                    captureHead(stand, seen);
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
